package com.lightcrafts.app;

import com.lightcrafts.application.browser.BrowserOperations;
import com.lightcrafts.ui.frame.ComboFrame;

import java.io.File;
import java.util.List;

public final class ApplicationBrowserOperations implements BrowserOperations {
    private final ComboFrame frame;

    public ApplicationBrowserOperations(ComboFrame frame) {
        this.frame = frame;
    }

    @Override
    public void notifyRecentFolder(File folder) {
        Application.notifyRecentFolder(folder);
    }

    @Override
    public void copyFiles(List<File> files, File folder) {
        Application.copyFiles(frame, files, folder);
    }

    @Override
    public void moveFiles(List<File> files, File folder) {
        Application.moveFiles(frame, files, folder);
    }
}
