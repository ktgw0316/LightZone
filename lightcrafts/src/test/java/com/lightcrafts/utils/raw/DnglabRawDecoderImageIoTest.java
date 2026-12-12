package com.lightcrafts.utils.raw;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class DnglabRawDecoderImageIoTest {

    @Test
    void decodesRawImageAndEmbeddedImagesThroughRawlerImageIo() throws Exception {
        final Path rawFile = Path.of(System.getProperty(
                "rawler.test.raw", "/tmp/Canon_EOS_R6_Mark_III.CR3"));
        assumeTrue(Files.isRegularFile(rawFile),
                "RAW integration fixture is not available: " + rawFile);

        try (var decoder = new DnglabRawDecoder(rawFile.toString())) {
            assertTrue(decoder.decodable());
            assertEquals(3, decoder.rawColors());
            assertNotNull(decoder.getMake());
            assertFalse(decoder.getMake().isBlank());
            assertNotNull(decoder.getModel());
            assertFalse(decoder.getModel().isBlank());

            final var raw = decoder.getImage();
            assertEquals(decoder.getImageWidth(), raw.getWidth());
            assertEquals(decoder.getImageHeight(), raw.getHeight());
            assertEquals(1, raw.getSampleModel().getNumBands());

            final var preview = decoder.getPreview();
            assertTrue(preview.getWidth() > 0);
            assertTrue(preview.getHeight() > 0);

            final var thumbnail = decoder.getThumbnail();
            assertTrue(thumbnail.getWidth() > 0);
            assertTrue(thumbnail.getHeight() > 0);
        }
    }
}
