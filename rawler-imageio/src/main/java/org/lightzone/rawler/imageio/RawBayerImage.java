package org.lightzone.rawler.imageio;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/**
 * Undemosaiced sensor samples and the metadata needed to interpret their CFA.
 */
public final class RawBayerImage {
    private final BufferedImage image;
    private final String cfaPattern;
    private final int bitsPerSample;
    private final int cfaWidth;
    private final int cfaHeight;
    private final float[] blackLevelPattern;
    private final int blackLevelWidth;
    private final int blackLevelHeight;
    private final int[] whiteLevels;
    private final Rectangle activeArea;

    RawBayerImage(
            BufferedImage image,
            String cfaPattern,
            int bitsPerSample,
            int cfaWidth,
            int cfaHeight,
            float[] blackLevelPattern,
            int blackLevelWidth,
            int blackLevelHeight,
            int[] whiteLevels,
            Rectangle activeArea) {
        this.image = image;
        this.cfaPattern = cfaPattern;
        this.bitsPerSample = bitsPerSample;
        this.cfaWidth = cfaWidth;
        this.cfaHeight = cfaHeight;
        this.blackLevelPattern = blackLevelPattern.clone();
        this.blackLevelWidth = blackLevelWidth;
        this.blackLevelHeight = blackLevelHeight;
        this.whiteLevels = whiteLevels.clone();
        this.activeArea = activeArea == null ? null : new Rectangle(activeArea);
    }

    public BufferedImage getImage() {
        return image;
    }

    public String getCfaPattern() {
        return cfaPattern;
    }

    public int getBitsPerSample() {
        return bitsPerSample;
    }

    public int getCfaWidth() {
        return cfaWidth;
    }

    public int getCfaHeight() {
        return cfaHeight;
    }

    public float[] getBlackLevelPattern() {
        return blackLevelPattern.clone();
    }

    public int getBlackLevelWidth() {
        return blackLevelWidth;
    }

    public int getBlackLevelHeight() {
        return blackLevelHeight;
    }

    public int[] getWhiteLevels() {
        return whiteLevels.clone();
    }

    public Rectangle getActiveArea() {
        return activeArea == null ? null : new Rectangle(activeArea);
    }
}
