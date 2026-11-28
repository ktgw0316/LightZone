package com.lightcrafts.shell.browser;

import com.lightcrafts.application.browser.BrowserSelectionStore;
import com.lightcrafts.utils.file.FileUtil;

import java.io.File;
import java.util.Optional;
import java.util.prefs.Preferences;

public final class PreferencesBrowserSelectionStore
    implements BrowserSelectionStore {

    private static final Preferences preferences =
        Preferences.userRoot().node("/com/lightcrafts/app");
    private static final String keyPrefix = "BrowserSelectionMemory";

    @Override
    public void remember(String folderPath, String selectedFilePath) {
        File folder = resolveAlias(folderPath);
        File selectedFile = resolveAlias(selectedFilePath);
        preferences.put(keyFor(folder), selectedFile.getAbsolutePath());
    }

    @Override
    public Optional<String> findRemembered(String folderPath) {
        String path = preferences.get(keyFor(resolveAlias(folderPath)), null);
        return Optional.ofNullable(path);
    }

    private static File resolveAlias(String path) {
        return FileUtil.resolveAliasFile(new File(path));
    }

    private static String keyFor(File folder) {
        return keyPrefix + folder.getAbsolutePath().hashCode();
    }
}
