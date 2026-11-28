package com.lightcrafts.application.browser;

import java.util.Optional;

public interface BrowserSelectionStore {
    void remember(String folderPath, String selectedFilePath);

    Optional<String> findRemembered(String folderPath);
}
