package org.lightzone.rawler.imageio;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.imageio.spi.IIORegistry;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.util.Iterator;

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
}
