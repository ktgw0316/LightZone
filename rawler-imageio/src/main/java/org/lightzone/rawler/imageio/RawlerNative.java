package org.lightzone.rawler.imageio;

import com.github.openjson.JSONArray;
import com.github.openjson.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.GroupLayout;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

final class RawlerNative {
    private static final long MAX_C_STRING_BYTES = 1024 * 1024;
    private static final Linker LINKER = Linker.nativeLinker();
    private static final GroupLayout IMAGE_LAYOUT = MemoryLayout.structLayout(
            ValueLayout.ADDRESS.withName("data"),
            ValueLayout.JAVA_LONG.withName("len"),
            ValueLayout.JAVA_INT.withName("width"),
            ValueLayout.JAVA_INT.withName("height"),
            ValueLayout.JAVA_INT.withName("channels"),
            MemoryLayout.paddingLayout(32));
    private static final GroupLayout BAYER_LAYOUT = MemoryLayout.structLayout(
            ValueLayout.ADDRESS.withName("data"),
            ValueLayout.JAVA_LONG.withName("len"),
            ValueLayout.JAVA_INT.withName("width"),
            ValueLayout.JAVA_INT.withName("height"),
            ValueLayout.JAVA_INT.withName("bitsPerSample"),
            MemoryLayout.paddingLayout(32));
    private static final GroupLayout RGB16_LAYOUT = MemoryLayout.structLayout(
            ValueLayout.ADDRESS.withName("data"),
            ValueLayout.JAVA_LONG.withName("len"),
            ValueLayout.JAVA_INT.withName("width"),
            ValueLayout.JAVA_INT.withName("height"),
            ValueLayout.JAVA_INT.withName("channels"),
            MemoryLayout.paddingLayout(32));
    private static final MethodHandle OPEN;
    private static final MethodHandle CLOSE;
    private static final MethodHandle DESCRIBE;
    private static final MethodHandle LAST_ERROR;
    private static final MethodHandle IMAGE;
    private static final MethodHandle FREE_IMAGE;
    private static final MethodHandle BAYER;
    private static final MethodHandle FREE_BAYER;
    private static final MethodHandle LINEAR_RGB16;
    private static final MethodHandle FREE_RGB16;
    private static final long IMAGE_DATA = IMAGE_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("data"));
    private static final long IMAGE_LEN = IMAGE_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("len"));
    private static final long IMAGE_WIDTH = IMAGE_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("width"));
    private static final long IMAGE_HEIGHT = IMAGE_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("height"));
    private static final long IMAGE_CHANNELS = IMAGE_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("channels"));
    private static final long BAYER_DATA = BAYER_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("data"));
    private static final long BAYER_LEN = BAYER_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("len"));
    private static final long BAYER_WIDTH = BAYER_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("width"));
    private static final long BAYER_HEIGHT = BAYER_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("height"));
    private static final long BAYER_BITS = BAYER_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("bitsPerSample"));
    private static final long RGB16_DATA = RGB16_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("data"));
    private static final long RGB16_LEN = RGB16_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("len"));
    private static final long RGB16_WIDTH = RGB16_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("width"));
    private static final long RGB16_HEIGHT = RGB16_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("height"));
    private static final long RGB16_CHANNELS = RGB16_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("channels"));

    static {
        loadLibrary();
        final SymbolLookup symbols = SymbolLookup.loaderLookup();
        OPEN = downcall(symbols, "lightzone_rawler_open",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        CLOSE = downcall(symbols, "lightzone_rawler_close", FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
        DESCRIBE = downcall(symbols, "lightzone_rawler_describe",
                FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        LAST_ERROR = downcall(symbols, "lightzone_rawler_last_error",
                FunctionDescriptor.of(ValueLayout.ADDRESS));
        IMAGE = downcall(symbols, "lightzone_rawler_image",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS,
                        ValueLayout.JAVA_INT, ValueLayout.ADDRESS));
        FREE_IMAGE = downcall(symbols, "lightzone_rawler_free_image",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
        BAYER = downcall(symbols, "lightzone_rawler_bayer",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        FREE_BAYER = downcall(symbols, "lightzone_rawler_free_bayer",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
        LINEAR_RGB16 = downcall(symbols, "lightzone_rawler_linear_rgb16",
                FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        FREE_RGB16 = downcall(symbols, "lightzone_rawler_free_rgb16",
                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
    }

    private RawlerNative() {}

    static MemorySegment open(String path) throws IOException {
        try (Arena arena = Arena.ofConfined()) {
            final MemorySegment handle = (MemorySegment) OPEN.invokeExact(arena.allocateFrom(path));
            if (handle.address() == 0) {
                throw new IOException(lastError());
            }
            return handle;
        } catch (IOException e) {
            throw e;
        } catch (Throwable e) {
            throw new IOException("Could not open RAW image with Rawler", e);
        }
    }

    static void close(MemorySegment handle) {
        try {
            CLOSE.invokeExact(handle);
        } catch (Throwable e) {
            throw new IllegalStateException("Could not close Rawler image", e);
        }
    }

    static JSONObject describe(MemorySegment handle) throws IOException {
        try {
            final MemorySegment address = (MemorySegment) DESCRIBE.invokeExact(handle);
            if (address.address() == 0) {
                throw new IOException(lastError());
            }
            return new JSONObject(readCString(address));
        } catch (IOException e) {
            throw e;
        } catch (Throwable e) {
            throw new IOException("Could not read Rawler metadata", e);
        }
    }

    static RgbImage render(MemorySegment handle) throws IOException {
        return image(handle, 2, "developed");
    }

    static RgbImage embeddedImage(MemorySegment handle, int mode) throws IOException {
        return image(handle, mode, mode == 0 ? "preview" : "thumbnail");
    }

    private static RgbImage image(MemorySegment handle, int mode, String description) throws IOException {
        try (Arena arena = Arena.ofConfined()) {
            final MemorySegment out = arena.allocate(IMAGE_LAYOUT);
            final int status = (int) IMAGE.invokeExact(handle, mode, out);
            if (status != 0) {
                throw new IOException(lastError());
            }
            final MemorySegment data = out.get(ValueLayout.ADDRESS, IMAGE_DATA);
            final long len = out.get(ValueLayout.JAVA_LONG, IMAGE_LEN);
            try {
                final int width = out.get(ValueLayout.JAVA_INT, IMAGE_WIDTH);
                final int height = out.get(ValueLayout.JAVA_INT, IMAGE_HEIGHT);
                final int channels = out.get(ValueLayout.JAVA_INT, IMAGE_CHANNELS);
                if (data.address() == 0 || len <= 0 || len > Integer.MAX_VALUE
                        || channels != 3 || len != (long) width * height * channels) {
                    throw new IOException("Rawler returned an invalid " + description + " image");
                }
                final byte[] pixels = new byte[(int) len];
                MemorySegment.ofArray(pixels).copyFrom(
                        MemorySegment.ofAddress(data.address()).reinterpret(len));
                return new RgbImage(width, height, pixels);
            } finally {
                FREE_IMAGE.invokeExact(data, len);
            }
        } catch (IOException e) {
            throw e;
        } catch (Throwable e) {
            throw new IOException("Could not read RAW " + description + " image", e);
        }
    }

    static java.awt.image.BufferedImage toBufferedImage(RgbImage image) {
        final var colorModel = new java.awt.image.ComponentColorModel(
                java.awt.color.ColorSpace.getInstance(java.awt.color.ColorSpace.CS_sRGB),
                false, false, java.awt.Transparency.OPAQUE, java.awt.image.DataBuffer.TYPE_BYTE);
        final var dataBuffer = new java.awt.image.DataBufferByte(image.pixels(), image.pixels().length);
        final var raster = java.awt.image.Raster.createInterleavedRaster(
                dataBuffer, image.width(), image.height(), 3 * image.width(), 3,
                new int[]{0, 1, 2}, null);
        return new java.awt.image.BufferedImage(colorModel, raster, false, null);
    }

    static BayerSamples bayer(MemorySegment handle) throws IOException {
        try (Arena arena = Arena.ofConfined()) {
            final MemorySegment out = arena.allocate(BAYER_LAYOUT);
            final int status = (int) BAYER.invokeExact(handle, out);
            if (status != 0) {
                throw new IOException(lastError());
            }
            final MemorySegment data = out.get(ValueLayout.ADDRESS, BAYER_DATA);
            final long len = out.get(ValueLayout.JAVA_LONG, BAYER_LEN);
            try {
                final int width = out.get(ValueLayout.JAVA_INT, BAYER_WIDTH);
                final int height = out.get(ValueLayout.JAVA_INT, BAYER_HEIGHT);
                final int bitsPerSample = out.get(ValueLayout.JAVA_INT, BAYER_BITS);
                if (data.address() == 0 || len <= 0 || len > Integer.MAX_VALUE
                        || len != (long) width * height) {
                    throw new IOException("Rawler returned an invalid Bayer image");
                }
                final short[] samples = new short[(int) len];
                MemorySegment.ofArray(samples).copyFrom(
                        MemorySegment.ofAddress(data.address()).reinterpret(len * Short.BYTES));
                return new BayerSamples(width, height, bitsPerSample, samples);
            } finally {
                FREE_BAYER.invokeExact(data, len);
            }
        } catch (IOException e) {
            throw e;
        } catch (Throwable e) {
            throw new IOException("Could not decode Bayer data", e);
        }
    }

    static LinearRgbImage linearRgb16(MemorySegment handle) throws IOException {
        try (Arena arena = Arena.ofConfined()) {
            final MemorySegment out = arena.allocate(RGB16_LAYOUT);
            final int status = (int) LINEAR_RGB16.invokeExact(handle, out);
            if (status != 0) {
                throw new IOException(lastError());
            }
            final MemorySegment data = out.get(ValueLayout.ADDRESS, RGB16_DATA);
            final long len = out.get(ValueLayout.JAVA_LONG, RGB16_LEN);
            try {
                final int width = out.get(ValueLayout.JAVA_INT, RGB16_WIDTH);
                final int height = out.get(ValueLayout.JAVA_INT, RGB16_HEIGHT);
                final int channels = out.get(ValueLayout.JAVA_INT, RGB16_CHANNELS);
                if (data.address() == 0 || len <= 0 || len > Integer.MAX_VALUE
                        || width <= 0 || height <= 0 || channels != 3
                        || len != (long) width * height * channels) {
                    throw new IOException("Rawler returned an invalid linear RGB image");
                }
                final short[] samples = new short[(int) len];
                MemorySegment.ofArray(samples).copyFrom(
                        MemorySegment.ofAddress(data.address()).reinterpret(len * Short.BYTES));
                return new LinearRgbImage(width, height, samples);
            } finally {
                FREE_RGB16.invokeExact(data, len);
            }
        } catch (IOException e) {
            throw e;
        } catch (Throwable e) {
            throw new IOException("Could not render linear 16-bit RGB with Rawler", e);
        }
    }

    static String lastError() {
        try {
            final MemorySegment error = (MemorySegment) LAST_ERROR.invokeExact();
            return error.address() == 0 ? "Unknown Rawler error" : readCString(error);
        } catch (Throwable e) {
            return "Could not read Rawler error";
        }
    }

    private static String readCString(MemorySegment address) {
        return address.reinterpret(MAX_C_STRING_BYTES).getString(0);
    }

    private static MethodHandle downcall(SymbolLookup symbols, String name, FunctionDescriptor descriptor) {
        return LINKER.downcallHandle(symbols.find(name).orElseThrow(), descriptor);
    }

    private static void loadLibrary() {
        final String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        final String platform;
        final String filename;
        if (os.startsWith("mac")) {
            platform = "macos";
            filename = "liblzrawler.dylib";
        } else if (os.startsWith("windows")) {
            platform = "windows";
            filename = "lzrawler.dll";
        } else if (os.startsWith("linux")) {
            platform = "linux";
            filename = "liblzrawler.so";
        } else {
            throw new UnsupportedOperationException("Unsupported Rawler platform: " + os);
        }
        final String resourceName = "/META-INF/native/" + platform + "/" + filename;
        try (InputStream resource = RawlerNative.class.getResourceAsStream(resourceName)) {
            if (resource != null) {
                final Path extracted = Files.createTempFile("rawler-imageio-", suffix(filename));
                extracted.toFile().deleteOnExit();
                Files.copy(resource, extracted, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                System.load(extracted.toAbsolutePath().toString());
                return;
            }
        } catch (IOException e) {
            throw new IllegalStateException("Could not extract Rawler native library", e);
        }
        try {
            System.loadLibrary("lzrawler");
        } catch (UnsatisfiedLinkError e) {
            throw new IllegalStateException(
                    "Rawler native library is not bundled or available on java.library.path", e);
        }
    }

    private static String suffix(String filename) {
        final int extension = filename.lastIndexOf('.');
        return extension < 0 ? ".native" : filename.substring(extension);
    }

    private static int[] intArray(JSONObject json, String key) {
        final JSONArray values = json.optJSONArray(key);
        if (values == null) {
            return new int[0];
        }
        final int[] result = new int[values.length()];
        for (int i = 0; i < result.length; i++) {
            result[i] = values.optInt(i);
        }
        return result;
    }

    static RawImage bayerImage(MemorySegment handle, JSONObject metadata) throws IOException {
        final BayerSamples raw = bayer(handle);
        final int expectedBits = metadata.optInt("bitsPerSample", raw.bitsPerSample());
        if (raw.bitsPerSample() != expectedBits) {
            throw new IOException("Rawler Bayer bit depth changed during decoding");
        }
        final var colorModel = new java.awt.image.ComponentColorModel(
                java.awt.color.ColorSpace.getInstance(java.awt.color.ColorSpace.CS_GRAY),
                false, false, java.awt.Transparency.OPAQUE, java.awt.image.DataBuffer.TYPE_USHORT);
        final var buffer = new java.awt.image.DataBufferUShort(raw.samples(), raw.samples().length);
        final var raster = java.awt.image.Raster.createInterleavedRaster(
                buffer, raw.width(), raw.height(), raw.width(), 1, new int[]{0}, null);
        final var image = new java.awt.image.BufferedImage(colorModel, raster, false, null);
        final JSONArray black = metadata.optJSONArray("blackLevelPattern");
        final float[] blackLevels = new float[black == null ? 0 : black.length()];
        for (int i = 0; i < blackLevels.length; i++) {
            blackLevels[i] = (float) black.optDouble(i);
        }
        final JSONArray active = metadata.optJSONArray("activeArea");
        final java.awt.Rectangle activeArea = active == null || active.length() != 4
                ? null
                : new java.awt.Rectangle(active.optInt(0), active.optInt(1),
                        active.optInt(2), active.optInt(3));
        return new RawImage(
                image,
                metadata.optString("cfaPattern", ""),
                raw.bitsPerSample(),
                metadata.optInt("cfaWidth"),
                metadata.optInt("cfaHeight"),
                blackLevels,
                metadata.optInt("blackLevelWidth"),
                metadata.optInt("blackLevelHeight"),
                intArray(metadata, "whiteLevels"),
                activeArea);
    }

    record RgbImage(int width, int height, byte[] pixels) {}
    record BayerSamples(int width, int height, int bitsPerSample, short[] samples) {}
}
