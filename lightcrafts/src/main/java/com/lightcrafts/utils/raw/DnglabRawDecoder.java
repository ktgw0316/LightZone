package com.lightcrafts.utils.raw;

import com.lightcrafts.image.BadImageFileException;
import com.lightcrafts.image.UnknownImageTypeException;
import com.lightcrafts.image.metadata.MetadataUtil;
import com.lightcrafts.jai.JAIContext;
import org.lightzone.rawler.imageio.LinearRgbImage;
import org.lightzone.rawler.imageio.RawlerImageMetadata;
import org.lightzone.rawler.imageio.RawlerImageReader;
import org.lightzone.rawler.imageio.RawlerImageReaderSpi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import java.awt.Transparency;
import java.awt.image.BufferedImage;
import java.awt.image.ComponentColorModel;
import java.awt.image.DataBuffer;
import java.awt.image.DataBufferUShort;
import java.awt.image.Raster;
import java.awt.image.RenderedImage;
import java.io.File;
import java.io.IOException;
import java.lang.ref.Cleaner;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicBoolean;

public final class DnglabRawDecoder extends RawDecoder implements AutoCloseable {

    private static final Logger logger = LoggerFactory.getLogger(DnglabRawDecoder.class);
    private static final Cleaner cleaner = Cleaner.create();

    private final String filePath;
    private final RawlerImageReader reader;
    private final RawlerImageMetadata metadata;
    private final Cleanup cleanup;
    private final Cleaner.Cleanable cleanable;

    public DnglabRawDecoder(String filePath) {
        this.filePath = filePath;

        RawlerImageReader openedReader = null;
        ImageInputStream openedStream = null;
        RawlerImageMetadata openedMetadata = null;
        try {
            openedStream = ImageIO.createImageInputStream(new File(filePath));
            if (openedStream == null) {
                throw new IOException("Could not create an ImageInputStream");
            }
            openedReader = (RawlerImageReader) new RawlerImageReaderSpi().createReaderInstance();
            openedReader.setInput(openedStream);
            openedMetadata = openedReader.getRawMetadata();
        } catch (IOException | RuntimeException e) {
            logger.debug("Rawler ImageIO could not open {}", filePath, e);
            close(openedReader, openedStream);
            openedReader = null;
            openedStream = null;
        }

        reader = openedReader;
        metadata = openedMetadata;
        cleanup = new Cleanup(reader, openedStream);
        cleanable = cleaner.register(this, cleanup);
    }

    @Override
    public boolean decodable() {
        return reader != null && !cleanup.closed.get()
                && (metadata.getChannels() != 1
                || metadata.getCfaWidth() > 0 && metadata.getCfaHeight() > 0);
    }

    @Override
    public void close() {
        cleanable.clean();
    }

    @Override
    public float[] getCameraMultipliers() {
        return metadata == null ? new float[4] : metadata.getCameraMultipliers();
    }

    @Override
    public float[][] getCameraRGB() {
        return metadata == null ? null : metadata.getCameraRgb();
    }

    @Override
    public float[] getDaylightMultipliers() {
        return metadata == null ? new float[4] : metadata.getDaylightMultipliers();
    }

    @Override
    public int getFilters() {
        return metadata == null ? -1 : metadata.getFilters();
    }

    @Override
    public synchronized RenderedImage getImage()
            throws BadImageFileException, UnknownImageTypeException {
        ensureDecodable();
        try {
            return toBufferedImage(reader.readLinearRgb16(0));
        } catch (IOException | RuntimeException e) {
            throw badImage(e);
        }
    }

    @Override
    public synchronized RenderedImage getPreview()
            throws BadImageFileException, UnknownImageTypeException {
        ensureDecodable();
        try {
            return reader.readPreview(0);
        } catch (IOException | RuntimeException e) {
            throw badImage(e);
        }
    }

    @Override
    public synchronized RenderedImage getThumbnail()
            throws UnknownImageTypeException, BadImageFileException {
        ensureDecodable();
        try {
            if (reader.getNumThumbnails(0) > 0) {
                return reader.readThumbnail(0, 0);
            }
            return reader.readPreview(0);
        } catch (IOException | RuntimeException e) {
            throw badImage(e);
        }
    }

    @Override
    public int getImageWidth() {
        return metadata == null ? 0 : metadata.getWidth();
    }

    @Override
    public int getImageHeight() {
        return metadata == null ? 0 : metadata.getHeight();
    }

    @Override
    public int getRawWidth() {
        return metadata == null ? 0 : metadata.getRawWidth();
    }

    @Override
    public int getRawHeight() {
        return metadata == null ? 0 : metadata.getRawHeight();
    }

    @Override
    public int getThumbWidth() {
        return metadata == null ? 0 : metadata.getThumbnailWidth();
    }

    @Override
    public int getThumbHeight() {
        return metadata == null ? 0 : metadata.getThumbnailHeight();
    }

    @Override
    public String getMake() {
        return metadata == null ? null : metadata.getMake();
    }

    @Override
    public String getModel() {
        return metadata == null ? null : metadata.getModel();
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
        final long timestamp = metadata == null ? 0 : metadata.getCaptureTimeMillis();
        return timestamp == 0 ? null
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), ZoneOffset.UTC);
    }

    @Override
    public float getAperture() {
        return metadata == null ? 0 : metadata.getAperture();
    }

    @Override
    public float getFocalLength() {
        return metadata == null ? 0 : metadata.getFocalLength();
    }

    @Override
    public int getISO() {
        return metadata == null ? 0 : metadata.getIso();
    }

    @Override
    public float getShutterSpeed() {
        return metadata == null ? 0 : metadata.getShutterSpeed();
    }

    @Override
    public int rawColors() {
        return metadata == null ? 0 : metadata.getRawColors();
    }

    private void ensureDecodable() throws BadImageFileException {
        if (!decodable()) {
            throw badImage(new IllegalStateException(
                    cleanup.closed.get() ? "Rawler ImageIO reader is closed"
                            : "Rawler cannot decode this file"));
        }
    }

    private BadImageFileException badImage(Exception cause) {
        return new BadImageFileException(new File(filePath), "Rawler ImageIO: " + cause.getMessage());
    }

    private static BufferedImage toBufferedImage(LinearRgbImage linear) {
        final short[] samples = linear.getSamples();
        final var dataBuffer = new DataBufferUShort(samples, samples.length);
        final var raster = Raster.createInterleavedRaster(
                dataBuffer, linear.getWidth(), linear.getHeight(),
                linear.getWidth() * 3, 3, new int[]{0, 1, 2}, null);
        final var colorModel = new ComponentColorModel(
                JAIContext.linearColorSpace, false, false, Transparency.OPAQUE,
                DataBuffer.TYPE_USHORT);
        return new BufferedImage(colorModel, raster, false, null);
    }

    private static void close(RawlerImageReader reader, ImageInputStream stream) {
        if (reader != null) {
            try {
                reader.dispose();
            } catch (RuntimeException e) {
                logger.warn("Could not dispose Rawler ImageIO reader", e);
            }
        }
        if (stream != null) {
            try {
                stream.close();
            } catch (IOException e) {
                logger.warn("Could not close RAW ImageInputStream", e);
            }
        }
    }

    private static final class Cleanup implements Runnable {
        private final RawlerImageReader reader;
        private final ImageInputStream stream;
        private final AtomicBoolean closed = new AtomicBoolean();

        private Cleanup(RawlerImageReader reader, ImageInputStream stream) {
            this.reader = reader;
            this.stream = stream;
        }

        @Override
        public void run() {
            if (closed.compareAndSet(false, true)) {
                close(reader, stream);
            }
        }
    }
}
