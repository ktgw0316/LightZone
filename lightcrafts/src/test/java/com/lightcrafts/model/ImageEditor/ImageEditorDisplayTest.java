package com.lightcrafts.model.ImageEditor;

import org.eclipse.imagen.ImageLayout;
import org.eclipse.imagen.OpImage;
import org.eclipse.imagen.TileCache;
import org.eclipse.imagen.TileRequest;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Vector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ImageEditorDisplayTest {

    @Test
    void evictedValidTileIsRequestedAgain() throws Exception {
        var image = new TestPlanarImage();
        var display = new ImageEditorDisplay(null, null);
        display.set(image, false);

        try {
            var validBackground = (boolean[][]) field("validImageBackground").get(display);
            validBackground[0][0] = true;

            var backgroundCache = field("backgroundCache").get(display);
            backgroundCache.getClass().getMethod("clear").invoke(backgroundCache);

            var canvas = new BufferedImage(256, 256, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = canvas.createGraphics();
            try {
                Method drawBackground = ImageEditorDisplay.class.getDeclaredMethod(
                        "drawBackgroundTile", Graphics2D.class, Point.class,
                        Rectangle.class, WritableRaster.class);
                drawBackground.setAccessible(true);
                drawBackground.invoke(display, graphics, new Point(0, 0),
                        new Rectangle(0, 0, 256, 256), null);
            } finally {
                graphics.dispose();
            }

            Method updateStatus = ImageEditorDisplay.class.getDeclaredMethod(
                    "updateTileComputingStatus", Point[].class, Rectangle.class);
            updateStatus.setAccessible(true);
            updateStatus.invoke(display, new Point[]{new Point(0, 0)},
                    new Rectangle(0, 0, 256, 256));

            assertFalse(validBackground[0][0]);
            assertEquals(1, image.queuedRequests);
        } finally {
            display.dispose();
        }
    }

    private static Field field(String name) throws NoSuchFieldException {
        var field = ImageEditorDisplay.class.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static final class TestPlanarImage extends OpImage {
        private int queuedRequests;
        private final TileCache tileCache = (TileCache) Proxy.newProxyInstance(
                TileCache.class.getClassLoader(), new Class<?>[]{TileCache.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("getTiles")) {
                        return new Raster[((Point[]) args[1]).length];
                    }
                    return null;
                });

        private TestPlanarImage() {
            super(new Vector<>(),
                    new ImageLayout(0, 0, 256, 256, 0, 0, 256, 256, null, null),
                    null, false);
        }

        @Override
        public Raster getTile(int tileX, int tileY) {
            return null;
        }

        @Override
        public TileCache getTileCache() {
            return tileCache;
        }

        @Override
        public TileRequest queueTiles(Point[] tileIndices) {
            queuedRequests++;
            return null;
        }

        @Override
        public void cancelTiles(TileRequest request, Point[] tileIndices) {
        }

        @Override
        public Rectangle mapSourceRect(Rectangle sourceRect, int sourceIndex) {
            return sourceRect;
        }

        @Override
        public Rectangle mapDestRect(Rectangle destRect, int sourceIndex) {
            return destRect;
        }
    }
}
