package org.lightzone.rawler.imageio;

import javax.imageio.ImageReader;
import javax.imageio.spi.ImageReaderSpi;
import javax.imageio.stream.ImageInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class RawlerImageReaderSpi extends ImageReaderSpi {
    private static final String[] NAMES = {
            "ARI", "ARW", "ARQ", "CR2", "CR3", "CRM", "CRW", "DCR", "DCS", "DNG",
            "ERF", "IIQ", "KDC", "MEF", "MOS", "MRW", "NEF", "NRW", "ORF", "ORI",
            "PEF", "RAF", "RAW", "RW2", "RWL", "SRW", "STI", "3FR", "FFF", "X3F", "QTK"
    };
    private static final String[] SUFFIXES = NAMES;

    public RawlerImageReaderSpi() {
        super("LightZone", "1.0", NAMES, SUFFIXES,
                new String[]{"image/x-raw"}, RawlerImageReader.class.getName(),
                new Class<?>[]{ImageInputStream.class}, null,
                false, null, null, null, null,
                false, null, null, null, null);
    }

    @Override
    public boolean canDecodeInput(Object source) throws IOException {
        if (!(source instanceof ImageInputStream input)) {
            return false;
        }
        final long position = input.getStreamPosition();
        final int bitOffset = input.getBitOffset();
        final Path probe = Files.createTempFile("rawler-imageio-probe-", ".raw");
        try {
            try (var output = Files.newOutputStream(probe)) {
                final byte[] buffer = new byte[64 * 1024];
                int count;
                while ((count = input.read(buffer)) >= 0) {
                    if (count > 0) {
                        output.write(buffer, 0, count);
                    } else {
                        final int value = input.read();
                        if (value < 0) {
                            break;
                        }
                        output.write(value);
                    }
                }
            }
            try {
                final var handle = RawlerNative.open(probe.toAbsolutePath().toString());
                try {
                    return true;
                } finally {
                    RawlerNative.close(handle);
                }
            } catch (IOException unsupported) {
                return false;
            }
        } finally {
            try {
                input.seek(position);
                input.setBitOffset(bitOffset);
            } finally {
                Files.deleteIfExists(probe);
            }
        }
    }

    @Override
    public ImageReader createReaderInstance(Object extension) {
        return new RawlerImageReader(this);
    }

    @Override
    public String getDescription(Locale locale) {
        return "Rawler camera RAW ImageIO reader";
    }
}
