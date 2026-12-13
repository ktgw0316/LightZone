package org.lightzone.rawler.imageio;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.spi.IIORegistry;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;

import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RawlerImageReaderSpiTest {
    @Test
    void readerIsRegisteredAsAnImageIoServiceProvider() {
        ImageIO.scanForPlugins();
        final Iterator<ImageReaderSpi> providers =
                IIORegistry.getDefaultInstance().getServiceProviders(ImageReaderSpi.class, true);
        boolean found = false;
        while (providers.hasNext()) {
            if (providers.next() instanceof RawlerImageReaderSpi) {
                found = true;
                break;
            }
        }
        assertTrue(found);
    }

    @Test
    void rejectsUnsupportedDataAndRestoresStreamPosition() throws Exception {
        final var input = new MemoryCacheImageInputStream(
                new ByteArrayInputStream(new byte[]{0x01, 0x02, 0x03, 0x04}));
        input.setBitOffset(3);

        assertFalse(new RawlerImageReaderSpi().canDecodeInput(input));
        assertEquals(0, input.getStreamPosition());
        assertEquals(3, input.getBitOffset());
        input.close();
    }

    @Test
    void createsTheRawlerReader() throws Exception {
        final ImageReaderSpi spi = new RawlerImageReaderSpi();
        assertInstanceOf(RawlerImageReader.class, spi.createReaderInstance());
    }

    @Test
    void readsCanonEosR6MarkIiiCr3WhenFixtureIsAvailable() throws Exception {
        final Path rawFile = Path.of(System.getProperty(
                "rawler.test.raw", "/tmp/Canon_EOS_R6_Mark_III.CR3"));
        assumeTrue(Files.isRegularFile(rawFile),
                "RAW integration fixture is not available: " + rawFile);

        ImageIO.scanForPlugins();
        try (var input = ImageIO.createImageInputStream(rawFile.toFile())) {
            assertTrue(input != null, "Could not open RAW integration fixture");
            final Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            RawlerImageReader reader = null;
            while (readers.hasNext()) {
                final ImageReader candidate = readers.next();
                if (candidate instanceof RawlerImageReader rawlerReader) {
                    reader = rawlerReader;
                    break;
                }
                candidate.dispose();
            }
            assertTrue(reader != null, "ImageIO did not select the Rawler reader for the CR3");
            try {
                reader.setInput(input);
                final var developed = reader.read(0);
                assertTrue(developed.getWidth() > 0);
                assertTrue(developed.getHeight() > 0);
                assertEquals(reader.getWidth(0), developed.getWidth());
                assertEquals(reader.getHeight(0), developed.getHeight());
                assertEquals(3, developed.getColorModel().getNumColorComponents());
                writeImage(developed, rawFile.resolveSibling(
                        outputBaseName(rawFile) + "_developed.png"));

                final LinearRgbImage linear = reader.readLinearRgb16(0);
                assertEquals(reader.getRawMetadata().getWidth(), linear.getWidth());
                assertEquals(reader.getRawMetadata().getHeight(), linear.getHeight());
                assertEquals((long) linear.getWidth() * linear.getHeight() * 3,
                        linear.getSamples().length);

                final RawImage bayer = reader.readRaw(0);
                assertTrue(bayer.getImage().getWidth() > 0);
                assertTrue(bayer.getImage().getHeight() > 0);
                assertEquals(2, bayer.getCfaWidth());
                assertEquals(2, bayer.getCfaHeight());
                assertTrue(bayer.getBitsPerSample() > 0);
                assertTrue(bayer.getBitsPerSample() <= Short.SIZE);
                assertFalse(bayer.getCfaPattern().isBlank());
                assertEquals(java.awt.image.DataBuffer.TYPE_USHORT,
                        bayer.getImage().getRaster().getDataBuffer().getDataType());
                writeImage(bayer.getImage(), rawFile.resolveSibling(
                        outputBaseName(rawFile) + "_bayer.png"));
            } finally {
                reader.dispose();
            }
        }
    }

    private static void writeImage(java.awt.image.RenderedImage image, Path output)
            throws IOException {
        if (!ImageIO.write(image, "PNG", output.toFile())) {
            throw new IOException("No PNG ImageIO writer available for " + output);
        }
    }

    private static String outputBaseName(Path rawFile) {
        final String filename = rawFile.getFileName().toString();
        final int extension = filename.lastIndexOf('.');
        return extension > 0 ? filename.substring(0, extension) : filename;
    }
}
