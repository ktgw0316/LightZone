package com.lightcrafts.utils.raw;

import com.github.openjson.JSONArray;
import com.github.openjson.JSONObject;
import com.lightcrafts.image.BadImageFileException;
import com.lightcrafts.image.UnknownImageTypeException;
import com.lightcrafts.image.metadata.MetadataUtil;
import com.lightcrafts.jai.JAIContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.Transparency;
import java.awt.image.ColorModel;
import java.awt.color.ColorSpace;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferByte;
import java.awt.image.DataBufferUShort;
import java.awt.image.Raster;
import java.awt.image.RenderedImage;
import java.awt.image.WritableRaster;
import java.io.File;
import java.lang.foreign.MemorySegment;
import java.lang.ref.Cleaner;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

public final class DnglabRawDecoder extends RawDecoder {

    private static final Logger logger = LoggerFactory.getLogger(DnglabRawDecoder.class);
    private static final Cleaner cleaner = Cleaner.create();
    private static final int PREVIEW = 0;
    private static final int THUMBNAIL = 1;

    private final String filePath;
    private final Cleanup cleanup;
    private final Cleaner.Cleanable cleanable;
    private final MemorySegment handle;
    private volatile JSONObject info;

    public DnglabRawDecoder(String filePath) {
        this.filePath = filePath;
        handle = RawlerNative.open(filePath);
        cleanup = new Cleanup(handle.address());
        cleanable = cleaner.register(this, cleanup);
        if (handle.address() != 0) {
            try {
                info = parseInfo();
            } catch (RuntimeException e) {
                logger.warn("Could not read Rawler metadata for {}", filePath, e);
                cleanable.clean();
                info = new JSONObject();
            }
        } else {
            logger.debug("Rawler could not open {}: {}", filePath, RawlerNative.available()
                    ? RawlerNative.lastError()
                    : "native library unavailable");
            info = new JSONObject();
        }
    }

    @Override
    public boolean decodable() {
        return handle.address() != 0 && cleanup.handle.get() != 0;
    }

    @Override
    public float[] getCameraMultipliers() {
        return floatArray(info().optJSONArray("cameraMultipliers"), 4);
    }

    @Override
    public float[][] getCameraRGB() {
        final JSONArray matrix = info().optJSONArray("cameraRGB");
        if (matrix == null || matrix.length() != 3) {
            return null;
        }
        final float[][] result = new float[3][3];
        for (int row = 0; row < 3; row++) {
            result[row] = floatArray(matrix.optJSONArray(row), 3);
        }
        return result;
    }

    @Override
    public float[] getDaylightMultipliers() {
        return floatArray(info().optJSONArray("daylightMultipliers"), 4);
    }

    @Override
    public int getFilters() {
        return info().optInt("filters", -1);
    }

    @Override
    public synchronized RenderedImage getImage()
            throws BadImageFileException, UnknownImageTypeException {
        ensureDecodable();
        try {
            final JSONObject beforeDecode = info();
            final long capacity = Math.multiplyExact(
                    Math.multiplyExact((long) beforeDecode.getInt("rawWidth"),
                            beforeDecode.getInt("rawHeight")),
                    3L);
            final short[] pixels = RawlerNative.copyPixels(handle, capacity);
            info = parseInfo();
            final int width = getImageWidth();
            final int height = getImageHeight();
            final int channels = info().getInt("channels");
            final int expected = Math.multiplyExact(Math.multiplyExact(width, height), channels);
            if (pixels.length != expected) {
                throw new IllegalStateException(
                        "Rawler returned " + pixels.length + " samples for a " + width + "x" + height
                                + " image with " + channels + " channels");
            }
            final ColorModel colorModel = channels == 1
                    ? new ComponentColorModel(ColorSpace.getInstance(ColorSpace.CS_GRAY),
                            false, false, Transparency.OPAQUE, DataBuffer.TYPE_USHORT)
                    : JAIContext.colorModel_linear16;
            final DataBuffer buffer = new DataBufferUShort(pixels, expected);
            final WritableRaster raster = Raster.createInterleavedRaster(
                    buffer, width, height, channels * width, channels,
                    channels == 1 ? new int[]{0} : new int[]{0, 1, 2}, null);
            return new BufferedImage(colorModel, raster, false, null);
        } catch (RuntimeException e) {
            throw badImage(e);
        }
    }

    @Override
    public synchronized RenderedImage getPreview()
            throws BadImageFileException, UnknownImageTypeException {
        return getEmbeddedImage(PREVIEW);
    }

    @Override
    public synchronized RenderedImage getThumbnail()
            throws UnknownImageTypeException, BadImageFileException {
        return getEmbeddedImage(THUMBNAIL);
    }

    @Override
    public int getImageWidth() {
        return info().optInt("width", 0);
    }

    @Override
    public int getImageHeight() {
        return info().optInt("height", 0);
    }

    @Override
    public int getRawWidth() {
        return info().optInt("rawWidth", 0);
    }

    @Override
    public int getRawHeight() {
        return info().optInt("rawHeight", 0);
    }

    @Override
    public int getThumbWidth() {
        return info().optInt("thumbnailWidth", 0);
    }

    @Override
    public int getThumbHeight() {
        return info().optInt("thumbnailHeight", 0);
    }

    @Override
    public String getMake() {
        return info().optString("make", null);
    }

    @Override
    public String getModel() {
        return info().optString("model", null);
    }

    @Override
    public String getCameraMake(boolean includeModel) {
        String make = getMake();
        final String model = getModel();
        if (make == null || model == null) {
            return null;
        }
        make = make.toUpperCase();
        return includeModel ? MetadataUtil.undupMakeModel(make, model.toUpperCase()) : make;
    }

    @Override
    public LocalDateTime getCaptureDateTime() {
        final long timestamp = info().optLong("timestamp", 0);
        return timestamp == 0 ? null
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneOffset.UTC);
    }

    @Override
    public float getAperture() {
        return (float) info().optDouble("aperture", 0);
    }

    @Override
    public float getFocalLength() {
        return (float) info().optDouble("focalLength", 0);
    }

    @Override
    public int getISO() {
        return info().optInt("iso", 0);
    }

    @Override
    public float getShutterSpeed() {
        return (float) info().optDouble("shutter", 0);
    }

    @Override
    public int rawColors() {
        return info().optInt("rawColors", 0);
    }

    private RenderedImage getEmbeddedImage(int mode)
            throws BadImageFileException, UnknownImageTypeException {
        ensureDecodable();
        try {
            final RawlerNative.NativeImage image = RawlerNative.image(handle, mode);
            if (image.channels() != 3
                    || image.pixels().length != Math.multiplyExact(
                            Math.multiplyExact(image.width(), image.height()), image.channels())) {
                throw new UnknownImageTypeException("Unexpected Rawler preview format");
            }
            final var colorModel = new ComponentColorModel(
                    JAIContext.sRGBColorSpace, false, false, Transparency.OPAQUE, DataBuffer.TYPE_BYTE);
            final var dataBuffer = new DataBufferByte(image.pixels(), image.pixels().length);
            final var raster = Raster.createInterleavedRaster(
                    dataBuffer, image.width(), image.height(), 3 * image.width(), 3,
                    new int[]{0, 1, 2}, null);
            return new BufferedImage(colorModel, raster, false, null);
        } catch (RuntimeException e) {
            throw badImage(e);
        }
    }

    private JSONObject parseInfo() {
        return new JSONObject(RawlerNative.describe(handle));
    }

    private JSONObject info() {
        return info == null ? new JSONObject() : info;
    }

    private void ensureDecodable() throws BadImageFileException {
        if (!decodable()) {
            throw badImage(new IllegalStateException(
                    cleanup.handle.get() == 0 ? "Rawler decoder is closed" : "Rawler cannot decode this file"));
        }
    }

    private BadImageFileException badImage(Exception cause) {
        return new BadImageFileException(new File(filePath), "Rawler: " + cause.getMessage());
    }

    private static float[] floatArray(JSONArray values, int length) {
        final float[] result = new float[length];
        if (values != null) {
            for (int i = 0; i < Math.min(values.length(), length); i++) {
                result[i] = (float) values.optDouble(i, 0);
            }
        }
        return result;
    }

    private static final class Cleanup implements Runnable {
        private final AtomicLong handle;

        Cleanup(long handle) {
            this.handle = new AtomicLong(handle);
        }

        @Override
        public void run() {
            final long address = handle.getAndSet(0);
            if (address != 0) {
                RawlerNative.close(MemorySegment.ofAddress(address));
            }
        }
    }
}
