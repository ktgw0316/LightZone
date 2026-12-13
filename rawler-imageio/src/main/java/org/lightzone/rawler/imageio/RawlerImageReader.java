package org.lightzone.rawler.imageio;

import com.github.openjson.JSONObject;

import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.IIOException;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.foreign.MemorySegment;
import java.nio.file.Files;
import java.nio.file.Path;

public final class RawlerImageReader extends ImageReader {
    private ImageInputStream stream;
    private long streamPosition;
    private Path temporaryRaw;
    private MemorySegment handle;
    private JSONObject metadata;
    private RawlerNative.RgbImage renderedImage;

    RawlerImageReader(ImageReaderSpi provider) {
        super(provider);
    }

    @Override
    public void setInput(Object input, boolean seekForwardOnly, boolean ignoreMetadata) {
        if (input != null && !(input instanceof ImageInputStream)) {
            throw new IllegalArgumentException("Rawler ImageIO reader requires an ImageInputStream");
        }
        release();
        super.setInput(input, seekForwardOnly, ignoreMetadata);
        stream = (ImageInputStream) input;
        if (stream != null) {
            try {
                streamPosition = stream.getStreamPosition();
            } catch (IOException e) {
                throw new IllegalArgumentException("Could not read ImageInputStream position", e);
            }
        }
    }

    @Override
    public int getNumImages(boolean allowSearch) {
        return 1;
    }

    @Override
    public int getNumThumbnails(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        final RawlerImageMetadata rawMetadata = getRawMetadata();
        return rawMetadata.getThumbnailWidth() > 0 && rawMetadata.getThumbnailHeight() > 0 ? 1 : 0;
    }

    @Override
    public int getThumbnailWidth(int imageIndex, int thumbnailIndex) throws IOException {
        checkThumbnailIndex(imageIndex, thumbnailIndex);
        return getRawMetadata().getThumbnailWidth();
    }

    @Override
    public int getThumbnailHeight(int imageIndex, int thumbnailIndex) throws IOException {
        checkThumbnailIndex(imageIndex, thumbnailIndex);
        return getRawMetadata().getThumbnailHeight();
    }

    @Override
    public BufferedImage readThumbnail(int imageIndex, int thumbnailIndex) throws IOException {
        checkThumbnailIndex(imageIndex, thumbnailIndex);
        return RawlerNative.toBufferedImage(RawlerNative.embeddedImage(open(), 1));
    }

    /**
     * Reads Rawler's embedded preview, or its reduced-quality render fallback.
     */
    public BufferedImage readPreview(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        return RawlerNative.toBufferedImage(RawlerNative.embeddedImage(open(), 0));
    }

    @Override
    public int getWidth(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        return getRenderedImage().width();
    }

    @Override
    public int getHeight(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        return getRenderedImage().height();
    }

    @Override
    public java.util.Iterator<ImageTypeSpecifier> getImageTypes(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        return java.util.List.of(ImageTypeSpecifier.createFromBufferedImageType(
                BufferedImage.TYPE_3BYTE_BGR)).iterator();
    }

    @Override
    public IIOMetadata getStreamMetadata() {
        return null;
    }

    @Override
    public IIOMetadata getImageMetadata(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        getMetadata();
        return null;
    }

    @Override
    public BufferedImage read(int imageIndex, ImageReadParam param) throws IOException {
        checkImageIndex(imageIndex);
        final ImageReadParam readParam = param == null ? getDefaultReadParam() : param;
        if (readParam.getSourceBands() != null || readParam.getDestinationBands() != null) {
            throw new IIOException("Rawler reader does not support band selection");
        }
        clearAbortRequest();
        processImageStarted(imageIndex);
        final RawlerNative.RgbImage decoded = getRenderedImage();
        if (abortRequested()) {
            processReadAborted();
            return null;
        }
        final BufferedImage destination = getDestination(
                readParam, getImageTypes(imageIndex), decoded.width(), decoded.height());
        final Rectangle sourceRegion = new Rectangle();
        final Rectangle destinationRegion = new Rectangle();
        computeRegions(readParam, decoded.width(), decoded.height(), destination,
                sourceRegion, destinationRegion);
        final int xSubsampling = readParam.getSourceXSubsampling();
        final int ySubsampling = readParam.getSourceYSubsampling();
        final byte[] pixels = decoded.pixels();
        for (int y = 0; y < destinationRegion.height; y++) {
            final int sourceY = sourceRegion.y + y * ySubsampling;
            for (int x = 0; x < destinationRegion.width; x++) {
                final int sourceX = sourceRegion.x + x * xSubsampling;
                final int offset = (sourceY * decoded.width() + sourceX) * 3;
                final int rgb = ((pixels[offset] & 0xff) << 16)
                        | ((pixels[offset + 1] & 0xff) << 8)
                        | (pixels[offset + 2] & 0xff);
                destination.setRGB(destinationRegion.x + x, destinationRegion.y + y, rgb);
            }
        }
        if (abortRequested()) {
            processReadAborted();
            return null;
        }
        processImageProgress(100.0f);
        processImageComplete();
        return destination;
    }

    /**
     * Reads the sensor's undemosaiced single-band Bayer samples.
     */
    public RawImage readRaw(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        final JSONObject description = getMetadata();
        if (description.optInt("cfaWidth") != 2 || description.optInt("cfaHeight") != 2) {
            throw new IIOException("The RAW image does not use a 2x2 Bayer CFA");
        }
        return RawlerNative.bayerImage(open(), description);
    }

    /**
     * Reads a demosaiced linear ProPhoto RGB image as interleaved unsigned
     * 16-bit samples. This bypasses output tone curves and transfer encoding.
     */
    public LinearRgbImage readLinearRgb16(int imageIndex) throws IOException {
        checkImageIndex(imageIndex);
        return RawlerNative.linearRgb16(open());
    }

    /**
     * Returns Rawler's camera and sensor metadata for this image.
     */
    public RawlerImageMetadata getRawMetadata() throws IOException {
        return RawlerImageMetadata.from(getMetadata());
    }

    @Override
    public void dispose() {
        release();
        stream = null;
        super.dispose();
    }

    private void checkImageIndex(int imageIndex) {
        if (imageIndex != 0) {
            throw new IndexOutOfBoundsException("Rawler RAW files expose one image (index 0)");
        }
        if (stream == null) {
            throw new IllegalStateException("No ImageInputStream has been set");
        }
    }

    private void checkThumbnailIndex(int imageIndex, int thumbnailIndex) throws IOException {
        checkImageIndex(imageIndex);
        if (thumbnailIndex != 0 || getNumThumbnails(imageIndex) == 0) {
            throw new IndexOutOfBoundsException("RAW image has no thumbnail at index " + thumbnailIndex);
        }
    }

    private JSONObject getMetadata() throws IOException {
        open();
        return metadata;
    }

    private RawlerNative.RgbImage getRenderedImage() throws IOException {
        if (renderedImage == null) {
            renderedImage = RawlerNative.render(open());
        }
        return renderedImage;
    }

    private MemorySegment open() throws IOException {
        if (handle != null) {
            return handle;
        }
        if (stream == null) {
            throw new IllegalStateException("No ImageInputStream has been set");
        }
        temporaryRaw = Files.createTempFile("rawler-imageio-", ".raw");
        try {
            stream.seek(streamPosition);
            try (var output = Files.newOutputStream(temporaryRaw)) {
                final byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = stream.read(buffer)) >= 0) {
                    if (count > 0) {
                        output.write(buffer, 0, count);
                    } else {
                        final int value = stream.read();
                        if (value < 0) {
                            break;
                        }
                        output.write(value);
                    }
                }
            }
            handle = RawlerNative.open(temporaryRaw.toAbsolutePath().toString());
            metadata = RawlerNative.describe(handle);
            return handle;
        } catch (IOException | RuntimeException e) {
            release();
            if (e instanceof IOException ioException) {
                throw ioException;
            }
            throw new IIOException("Could not open RAW image with Rawler", e);
        }
    }

    private void release() {
        if (handle != null) {
            RawlerNative.close(handle);
            handle = null;
        }
        metadata = null;
        renderedImage = null;
        if (temporaryRaw != null) {
            try {
                Files.deleteIfExists(temporaryRaw);
            } catch (IOException e) {
                System.getLogger(RawlerImageReader.class.getName()).log(
                        System.Logger.Level.WARNING,
                        "Could not delete temporary RAW file " + temporaryRaw,
                        e);
                temporaryRaw.toFile().deleteOnExit();
            }
            temporaryRaw = null;
        }
    }
}
