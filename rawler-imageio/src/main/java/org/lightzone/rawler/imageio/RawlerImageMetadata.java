package org.lightzone.rawler.imageio;

import com.github.openjson.JSONArray;
import com.github.openjson.JSONObject;

/**
 * Camera and sensor metadata exposed by Rawler for a RAW image.
 */
public final class RawlerImageMetadata {
    private final String make;
    private final String model;
    private final int width;
    private final int height;
    private final int rawWidth;
    private final int rawHeight;
    private final int channels;
    private final int filters;
    private final int rawColors;
    private final int cfaWidth;
    private final int cfaHeight;
    private final int iso;
    private final float shutterSpeed;
    private final float aperture;
    private final float focalLength;
    private final long captureTimeMillis;
    private final int thumbnailWidth;
    private final int thumbnailHeight;
    private final float[] cameraMultipliers;
    private final float[][] cameraRgb;
    private final float[] daylightMultipliers;

    private RawlerImageMetadata(JSONObject json) {
        make = json.optString("make", null);
        model = json.optString("model", null);
        width = json.optInt("width");
        height = json.optInt("height");
        rawWidth = json.optInt("rawWidth");
        rawHeight = json.optInt("rawHeight");
        channels = json.optInt("channels");
        filters = json.optInt("filters", -1);
        rawColors = json.optInt("rawColors");
        cfaWidth = json.optInt("cfaWidth");
        cfaHeight = json.optInt("cfaHeight");
        iso = json.optInt("iso");
        shutterSpeed = (float) json.optDouble("shutter");
        aperture = (float) json.optDouble("aperture");
        focalLength = (float) json.optDouble("focalLength");
        captureTimeMillis = json.optLong("timestamp");
        thumbnailWidth = json.optInt("thumbnailWidth");
        thumbnailHeight = json.optInt("thumbnailHeight");
        cameraMultipliers = floatArray(json.optJSONArray("cameraMultipliers"), 4);
        cameraRgb = matrix(json.optJSONArray("cameraRGB"), 3, 3);
        daylightMultipliers = floatArray(json.optJSONArray("daylightMultipliers"), 4);
    }

    static RawlerImageMetadata from(JSONObject json) {
        return new RawlerImageMetadata(json);
    }

    public String getMake() {
        return make;
    }

    public String getModel() {
        return model;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public int getRawWidth() {
        return rawWidth;
    }

    public int getRawHeight() {
        return rawHeight;
    }

    public int getChannels() {
        return channels;
    }

    public int getFilters() {
        return filters;
    }

    public int getRawColors() {
        return rawColors;
    }

    public int getCfaWidth() {
        return cfaWidth;
    }

    public int getCfaHeight() {
        return cfaHeight;
    }

    public int getIso() {
        return iso;
    }

    public float getShutterSpeed() {
        return shutterSpeed;
    }

    public float getAperture() {
        return aperture;
    }

    public float getFocalLength() {
        return focalLength;
    }

    public long getCaptureTimeMillis() {
        return captureTimeMillis;
    }

    public int getThumbnailWidth() {
        return thumbnailWidth;
    }

    public int getThumbnailHeight() {
        return thumbnailHeight;
    }

    public float[] getCameraMultipliers() {
        return cameraMultipliers.clone();
    }

    public float[][] getCameraRgb() {
        return copyMatrix(cameraRgb);
    }

    public float[] getDaylightMultipliers() {
        return daylightMultipliers.clone();
    }

    private static float[] floatArray(JSONArray values, int length) {
        final float[] result = new float[length];
        if (values != null) {
            for (int i = 0; i < Math.min(values.length(), length); i++) {
                result[i] = (float) values.optDouble(i, 0);
            }
        }
        return result;
    }

    private static float[][] matrix(JSONArray values, int rows, int columns) {
        if (values == null || values.length() != rows) {
            return null;
        }
        final float[][] result = new float[rows][];
        for (int row = 0; row < rows; row++) {
            result[row] = floatArray(values.optJSONArray(row), columns);
        }
        return result;
    }

    private static float[][] copyMatrix(float[][] matrix) {
        if (matrix == null) {
            return null;
        }
        final float[][] result = new float[matrix.length][];
        for (int i = 0; i < matrix.length; i++) {
            result[i] = matrix[i].clone();
        }
        return result;
    }
}
