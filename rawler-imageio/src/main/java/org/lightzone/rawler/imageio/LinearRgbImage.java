package org.lightzone.rawler.imageio;

/**
 * Demosaiced, linear-light ProPhoto RGB samples in interleaved unsigned
 * 16-bit channel order.
 */
public final class LinearRgbImage {
    private final int width;
    private final int height;
    private final short[] samples;

    LinearRgbImage(int width, int height, short[] samples) {
        this.width = width;
        this.height = height;
        this.samples = samples;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    /**
     * Returns interleaved R, G, B samples. Interpret each short as unsigned
     * with {@code sample & 0xffff}.
     */
    public short[] getSamples() {
        return samples;
    }
}
