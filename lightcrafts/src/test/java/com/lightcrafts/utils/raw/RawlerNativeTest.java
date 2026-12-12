package com.lightcrafts.utils.raw;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RawlerNativeTest {

    @Test
    void loadsAndCallsRawlerNativeLibrary() {
        assertTrue(RawlerNative.available());

        final var missingFile =
                Path.of(System.getProperty("java.io.tmpdir"), "lightzone-rawler-" + UUID.randomUUID());
        assertEquals(0, RawlerNative.open(missingFile.toString()).address());
        assertFalse(RawlerNative.lastError().isBlank());
    }
}
