package com.lightcrafts.shell.document;

import com.lightcrafts.application.document.AutoSavePreference;

import java.util.prefs.Preferences;

public final class PreferencesAutoSavePreference implements AutoSavePreference {
    @Override
    public boolean isEnabled() {
        return Preferences.userRoot()
                .node("/com/lightcrafts/app")
                .getBoolean("AutoSave", true);
    }
}
