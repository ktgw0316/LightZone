package com.lightcrafts.application.browser;

import java.io.File;
import java.util.List;

public interface BrowserOperations {
    void notifyRecentFolder(File folder);

    void copyFiles(List<File> files, File folder);

    void moveFiles(List<File> files, File folder);
}
