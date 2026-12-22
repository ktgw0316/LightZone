package com.lightcrafts.model.ImageEditor;

import org.eclipse.imagen.PlanarImage;
import org.eclipse.imagen.TileRequest;
import org.junit.jupiter.api.Test;

import java.awt.Point;
import java.awt.image.Raster;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TileManagerTest {

    @Test
    void failedTileInBatchCanBeRetried() {
        var image = new TestPlanarImage();
        var manager = new TileManager();
        TileHandler handler = (tileX, tileY, context) -> {};
        var tiles = List.of(new Point(0, 0), new Point(1, 0));

        assertEquals(2, manager.queueTiles(image, 0, new ArrayList<>(tiles),
                false, false, handler));

        var failedRequest = image.requests.getFirst();
        manager.tileComputationFailure(this, new TileRequest[]{failedRequest},
                image, 1, 0, new RuntimeException("simulated tile failure"));
        assertEquals(1, manager.pendingTiles(image, 0));

        var failedTile = List.of(new Point(1, 0));
        assertEquals(1, manager.queueTiles(image, 0, new ArrayList<>(failedTile),
                false, false, handler));
        assertEquals(2, image.requests.size());
        assertEquals(failedTile, List.of(image.requests.getLast().getTileIndices()));
    }

    private static final class TestPlanarImage extends PlanarImage {
        private final List<TileRequest> requests = new ArrayList<>();

        @Override
        public Raster getTile(int tileX, int tileY) {
            throw new UnsupportedOperationException();
        }

        @Override
        public TileRequest queueTiles(Point[] tileIndices) {
            var request = new TestTileRequest(this, tileIndices);
            requests.add(request);
            return request;
        }
    }

    private record TestTileRequest(PlanarImage image, Point[] tileIndices)
            implements TileRequest {
        @Override
        public PlanarImage getImage() {
            return image;
        }

        @Override
        public Point[] getTileIndices() {
            return tileIndices.clone();
        }

        @Override
        public org.eclipse.imagen.TileComputationListener[] getTileListeners() {
            return null;
        }

        @Override
        public boolean isStatusAvailable() {
            return false;
        }

        @Override
        public int getTileStatus(int tileX, int tileY) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void cancelTiles(Point[] tileIndices) {
        }
    }
}
