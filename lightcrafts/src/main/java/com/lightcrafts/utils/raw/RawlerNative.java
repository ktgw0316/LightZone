package com.lightcrafts.utils.raw;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.GroupLayout;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;

final class RawlerNative {

    private static final Logger logger = LoggerFactory.getLogger(RawlerNative.class);
    private static final Linker linker = Linker.nativeLinker();
    private static final GroupLayout imageLayout =
            MemoryLayout.structLayout(
                    ValueLayout.ADDRESS.withName("data"),
                    ValueLayout.JAVA_LONG.withName("len"),
                    ValueLayout.JAVA_INT.withName("width"),
                    ValueLayout.JAVA_INT.withName("height"),
                    ValueLayout.JAVA_INT.withName("channels"));
    private static final long imageDataOffset = imageLayout.byteOffset(MemoryLayout.PathElement.groupElement("data"));
    private static final long imageLengthOffset = imageLayout.byteOffset(MemoryLayout.PathElement.groupElement("len"));
    private static final long imageWidthOffset = imageLayout.byteOffset(MemoryLayout.PathElement.groupElement("width"));
    private static final long imageHeightOffset = imageLayout.byteOffset(MemoryLayout.PathElement.groupElement("height"));
    private static final long imageChannelsOffset = imageLayout.byteOffset(MemoryLayout.PathElement.groupElement("channels"));

    private static final boolean available;
    private static final MethodHandle open;
    private static final MethodHandle close;
    private static final MethodHandle describe;
    private static final MethodHandle lastError;
    private static final MethodHandle copyPixels;
    private static final MethodHandle image;
    private static final MethodHandle freeImage;

    static {
        MethodHandle openHandle = null;
        MethodHandle closeHandle = null;
        MethodHandle describeHandle = null;
        MethodHandle lastErrorHandle = null;
        MethodHandle copyPixelsHandle = null;
        MethodHandle imageHandle = null;
        MethodHandle freeImageHandle = null;
        boolean loaded = false;
        try {
            System.loadLibrary("lzrawler");
            final SymbolLookup symbols = SymbolLookup.loaderLookup();
            openHandle = downcall(
                    symbols, "lightzone_rawler_open",
                    FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            closeHandle = downcall(
                    symbols, "lightzone_rawler_close",
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS));
            describeHandle = downcall(
                    symbols, "lightzone_rawler_describe",
                    FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            lastErrorHandle = downcall(
                    symbols, "lightzone_rawler_last_error",
                    FunctionDescriptor.of(ValueLayout.ADDRESS));
            copyPixelsHandle = downcall(
                    symbols, "lightzone_rawler_copy_pixels",
                    FunctionDescriptor.of(
                            ValueLayout.JAVA_LONG,
                            ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS,
                            ValueLayout.JAVA_LONG));
            imageHandle = downcall(
                    symbols, "lightzone_rawler_image",
                    FunctionDescriptor.of(
                            ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS,
                            ValueLayout.JAVA_INT,
                            ValueLayout.ADDRESS));
            freeImageHandle = downcall(
                    symbols, "lightzone_rawler_free_image",
                    FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_LONG));
            loaded = true;
        } catch (LinkageError | IllegalArgumentException | IllegalStateException e) {
            logger.warn("Rawler native library is unavailable", e);
        }
        open = openHandle;
        close = closeHandle;
        describe = describeHandle;
        lastError = lastErrorHandle;
        copyPixels = copyPixelsHandle;
        image = imageHandle;
        freeImage = freeImageHandle;
        available = loaded;
    }

    private RawlerNative() {}

    static boolean available() {
        return available;
    }

    static MemorySegment open(String path) {
        if (!available) {
            return MemorySegment.NULL;
        }
        try (Arena arena = Arena.ofConfined()) {
            final var handle =
                    (MemorySegment) open.invokeExact(arena.allocateFrom(path, StandardCharsets.UTF_8));
            return handle.address() == 0 ? MemorySegment.NULL : handle;
        } catch (Throwable e) {
            throw nativeFailure("Could not open RAW image", e);
        }
    }

    static void close(MemorySegment handle) {
        if (available && handle.address() != 0) {
            try {
                close.invokeExact(handle);
            } catch (Throwable e) {
                throw nativeFailure("Could not close RAW image", e);
            }
        }
    }

    static String describe(MemorySegment handle) {
        try {
            final MemorySegment result = (MemorySegment) describe.invokeExact(handle);
            if (result.address() == 0) {
                throw new IllegalStateException(lastError());
            }
            return result.getString(0, StandardCharsets.UTF_8);
        } catch (Throwable e) {
            throw nativeFailure("Could not read RAW image metadata", e);
        }
    }

    static short[] copyPixels(MemorySegment handle, long capacity) {
        if (capacity <= 0 || capacity > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Invalid RAW image buffer size: " + capacity);
        }
        try (Arena arena = Arena.ofConfined()) {
            final long byteSize = Math.multiplyExact(capacity, (long) Short.BYTES);
            final MemorySegment output = arena.allocate(byteSize, Short.BYTES);
            final long length = (long) copyPixels.invokeExact(handle, output, capacity);
            if (length < 0 || length > capacity) {
                throw new IllegalStateException(lastError());
            }
            final short[] result = new short[(int) length];
            MemorySegment.ofArray(result).copyFrom(output.asSlice(0, length * Short.BYTES));
            return result;
        } catch (Throwable e) {
            throw nativeFailure("Could not decode RAW image pixels", e);
        }
    }

    static NativeImage image(MemorySegment handle, int mode) {
        try (Arena arena = Arena.ofConfined()) {
            final MemorySegment result = arena.allocate(imageLayout);
            final int status = (int) image.invokeExact(handle, mode, result);
            if (status != 0) {
                throw new IllegalStateException(lastError());
            }
            final MemorySegment data = result.get(ValueLayout.ADDRESS, imageDataOffset);
            final long length = result.get(ValueLayout.JAVA_LONG, imageLengthOffset);
            final int width = result.get(ValueLayout.JAVA_INT, imageWidthOffset);
            final int height = result.get(ValueLayout.JAVA_INT, imageHeightOffset);
            final int channels = result.get(ValueLayout.JAVA_INT, imageChannelsOffset);
            try {
                if (data.address() == 0 || length <= 0 || length > Integer.MAX_VALUE) {
                    throw new IllegalStateException("Invalid image returned by Rawler");
                }
                final byte[] pixels = new byte[(int) length];
                MemorySegment.ofArray(pixels).copyFrom(
                        MemorySegment.ofAddress(data.address())
                                .reinterpret(length)
                                .asSlice(0, length));
                return new NativeImage(width, height, channels, pixels);
            } finally {
                freeImage.invokeExact(data, length);
            }
        } catch (Throwable e) {
            throw nativeFailure("Could not extract RAW preview", e);
        }
    }

    static String lastError() {
        try {
            final MemorySegment result = (MemorySegment) lastError.invokeExact();
            return result.address() == 0 ? "Unknown Rawler error" : result.getString(0, StandardCharsets.UTF_8);
        } catch (Throwable e) {
            return "Could not read Rawler error";
        }
    }

    private static MethodHandle downcall(
            SymbolLookup symbols, String name, FunctionDescriptor descriptor) {
        return linker.downcallHandle(symbols.find(name).orElseThrow(), descriptor);
    }

    private static IllegalStateException nativeFailure(String message, Throwable cause) {
        if (cause instanceof IllegalStateException stateException) {
            return stateException;
        }
        return new IllegalStateException(message, cause);
    }

    record NativeImage(int width, int height, int channels, byte[] pixels) {}
}
