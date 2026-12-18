package com.lightcrafts.model.ImageEditor;

import org.eclipse.imagen.ImageLayout;
import org.eclipse.imagen.PlanarImage;
import org.eclipse.imagen.TileRequest;
import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.Raster;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Vector;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

            Method updateStatus = ImageEditorDisplay.class.getDeclaredMethod(
                    "updateTileComputingStatus", Point[].class, Rectangle.class);
            updateStatus.setAccessible(true);
            updateStatus.invoke(display, new Point[]{new Point(0, 0)},
                    new Rectangle(0, 0, 256, 256));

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

    private static final class TestPlanarImage extends PlanarImage {
        private int queuedRequests;

        private TestPlanarImage() {
            super(new ImageLayout(0, 0, 256, 256, 0, 0, 256, 256, null, null),
                    new Vector<>(), null);
        }

        @Override
        public Raster getTile(int tileX, int tileY) {
            return null;
        }

        @Override
        public TileRequest queueTiles(Point[] tileIndices) {
            queuedRequests++;
            return null;
        }

        @Override
        public void cancelTiles(TileRequest request, Point[] tileIndices) {
        }
    }
}
