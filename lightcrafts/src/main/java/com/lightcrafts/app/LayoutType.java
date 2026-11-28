package com.lightcrafts.app;

import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

public enum LayoutType {
    Browser, Editor;

    @Nullable
    public static LayoutType fromString(String value) {
        return Arrays.stream(values())
                .filter(type -> type.name().equals(value))
                .findFirst()
                .orElse(null);
    }
}
