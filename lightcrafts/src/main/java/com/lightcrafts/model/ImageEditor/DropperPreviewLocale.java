package com.lightcrafts.model.ImageEditor;

public final class DropperPreviewLocale {
    private DropperPreviewLocale() {
    }

    public static String get(String key) {
        return Locale.LOCALE.get(key);
    }
}
