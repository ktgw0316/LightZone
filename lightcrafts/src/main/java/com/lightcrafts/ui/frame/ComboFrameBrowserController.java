package com.lightcrafts.ui.frame;

import com.lightcrafts.application.browser.BrowserOperations;
import com.lightcrafts.application.browser.BrowserSelectionStore;
import com.lightcrafts.image.ImageInfo;
import com.lightcrafts.platform.Platform;
import com.lightcrafts.platform.ProgressDialog;
import com.lightcrafts.ui.browser.ctrls.FolderCtrl;
import com.lightcrafts.ui.browser.folders.FolderBrowserPane;
import com.lightcrafts.ui.browser.model.ImageDatum;
import com.lightcrafts.ui.browser.model.ImageDatumComparator;
import com.lightcrafts.ui.browser.model.ImageList;
import com.lightcrafts.ui.browser.view.AbstractImageBrowser;
import com.lightcrafts.ui.browser.view.BrowserFactory;
import com.lightcrafts.ui.browser.view.ImageBrowserEvent;
import com.lightcrafts.ui.editor.assoc.DocumentDatabase;
import com.lightcrafts.ui.editor.DisabledEditor;
import com.lightcrafts.ui.browser.model.PreviewUpdater;
import com.lightcrafts.utils.filecache.FileCacheFactory;
import com.lightcrafts.utils.thread.ProgressThread;
import com.lightcrafts.utils.LocaleUtil;

import java.awt.EventQueue;
import java.awt.dnd.DnDConstants;
import java.awt.image.RenderedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class ComboFrameBrowserController {
    private final ComboFrameView view;
    private final BrowserSelectionStore browserSelectionStore;
    private final ComboFrameWindowController windowController;
    private final BrowserOperations browserOperations;
    private final LocaleUtil locale;
    private final Runnable closeDocumentForBrowserChange;
    private File lastSelectedFolder;

    public ComboFrameBrowserController(
            ComboFrameView view,
            BrowserSelectionStore browserSelectionStore,
            ComboFrameWindowController windowController,
            BrowserOperations browserOperations,
            LocaleUtil locale,
            Runnable closeDocumentForBrowserChange) {
        this.view = view;
        this.browserSelectionStore = browserSelectionStore;
        this.windowController = windowController;
        this.browserOperations = browserOperations;
        this.locale = locale;
        this.closeDocumentForBrowserChange = closeDocumentForBrowserChange;
    }

    public void showFolder(File folder, boolean useCache) {
        view.disposeBrowser();
        ImageList oldImages = view.imageList();
        if (oldImages != null) {
            oldImages.stop();
        }
        view.prepareForFolderChange();

        initializeImages(folder, useCache);

        AbstractImageBrowser browser = BrowserFactory.createRecent(
                view.imageList());
        view.installBrowser(browser);
        initializeBrowserSelection(folder);

        ImageList images = view.imageList();
        images.start();
        if (oldImages != null) {
            int pauses = oldImages.getPauseDepth();
            for (int n = 0; n < pauses; n++) {
                images.pause();
            }
        }
        view.updateMenus();
        view.setDisabledEditorText(disabledEditorText());
        view.setRecentFolder(folder);
        windowController.updateTitle();
    }

    public void collapse() {
        AbstractImageBrowser browser = view.browser();
        if (!BrowserFactory.isCollapsed(browser)) {
            ArrayList<File> files = browser.getSelectedFiles();
            view.disposeBrowser();
            view.installBrowser(BrowserFactory.createCollapsed(view.imageList()));
            view.browser().setSelectedFiles(files);
            view.updateMenus();
        }
    }

    public void expand() {
        AbstractImageBrowser browser = view.browser();
        if (BrowserFactory.isCollapsed(browser)) {
            ArrayList<File> files = browser.getSelectedFiles();
            view.disposeBrowser();
            view.installBrowser(BrowserFactory.createExpanded(view.imageList()));
            view.browser().setSelectedFiles(files);
            view.updateMenus();
        }
    }

    public void navigateToFolder(File folder) {
        FolderCtrl folders = view.folderCtrl();
        if (!folders.goToFolder(folder)) {
            return;
        }
        folders.restorePath(getKeyForFolder(folder));
        if (!view.isBrowserVisible()) {
            view.showBrowserPerspective();
        }
    }

    public void saveFolder(File folder) {
        FolderCtrl folders = view.folderCtrl();
        if (folder != null && folders.goToFolder(folder)) {
            folders.savePath(getKeyForFolder(folder));
        }
    }

    public static void clearFolder(File folder) {
        FolderBrowserPane.clearPath(getKeyForFolder(folder));
    }

    private static String getKeyForFolder(File folder) {
        return Integer.toString(folder.getAbsolutePath().hashCode());
    }

    public void folderSelectionChanged(File folder) {
        if (folder != null && folder.equals(lastSelectedFolder)) {
            return;
        }
        lastSelectedFolder = folder;
        saveFolder(folder);
        browserOperations.notifyRecentFolder(folder);
        showFolder(folder, true);
    }

    public void selectionChanged(ImageBrowserEvent event) {
        File file = event.getFile();
        if (file != null) {
            view.setImage(ImageInfo.getInstanceFor(file));
            rememberSelection(file);
        } else {
            view.setImage(null);
        }

        closeDocumentForBrowserChange.run();

        if (view.document() == null) {
            DisabledEditor editor = view.disabledEditor();
            editor.removeImages();
            view.editor().hideWait();

            List<PreviewUpdater> previews = event.getSelectedPreviews();
            int previewCount = previews.size();
            if (previewCount > 8) {
                view.editor().setDisabledText(
                        locale.get("TooManyPreviewsText", previewCount));
                return;
            } else {
                view.editor().setDisabledText(view.disabledEditorText());
            }
            for (PreviewUpdater preview : previews) {
                // Preview callbacks may outlive the disabled editor.
                RenderedImage image = preview.getImage(
                        (updater, updatedImage) -> {
                            if (view.editor() instanceof DisabledEditor) {
                                view.disabledEditor().updateImage(
                                        updater, updatedImage);
                            }
                        });
                editor.addImage(preview, image);
            }
        }
        view.updateMenus();
    }

    public void folderDropAccepted(List<File> files, File folder) {
        EventQueue.invokeLater(() -> EventQueue.invokeLater(() -> {
            int copyOrMove = view.browser().wasCopyOrMove();
            switch (copyOrMove) {
                case DnDConstants.ACTION_MOVE:
                    browserOperations.moveFiles(files, folder);
                    break;
                case DnDConstants.ACTION_COPY:
                    browserOperations.copyFiles(files, folder);
                    break;
            }
        }));
    }

    public void docFilesChanged(File imageFile) {
        if (view.browser() != null) {
            File folder = imageFile.getParentFile();
            if (folder != null && folder.equals(view.recentFolder())) {
                view.imageList().regroup();
            }
        }
    }

    public void initializeBrowserSelection(File folder) {
        ImageList images = view.imageList();
        File file = browserSelectionStore.findRemembered(
                folder.getAbsolutePath()).map(File::new).orElse(null);
        if (file == null) {
            Collection<ImageDatum> datums = images.getAllImageData();
            if (!datums.isEmpty()) {
                file = datums.iterator().next().getFile();
            }
        }
        if (file != null) {
            Collection<File> files = Collections.singleton(file);
            EventQueue.invokeLater(() -> {
                if (view.browser() != null) {
                    view.browser().setSelectedFiles(files);
                }
            });
        }
    }

    public void rememberSelection(File file) {
        File folder = file.getParentFile();
        if (folder != null) {
            browserSelectionStore.remember(
                    folder.getAbsolutePath(), file.getAbsolutePath());
        }
    }

    public String disabledEditorText() {
        ImageList images = view.imageList();
        return view.disabledEditorTextFor(images);
    }

    public void initializeImages(File directory, boolean useCache) {
        ProgressDialog dialog = Platform.getPlatform().getProgressDialog();
        ProgressThread thread = new ProgressThread(dialog) {
            @Override
            public void run() {
                DocumentDatabase.addDocumentDirectory(directory);
                view.setImageList(new ImageList(
                        directory,
                        100,
                        FileCacheFactory.get(directory),
                        useCache,
                        ImageDatumComparator.CaptureTime,
                        getProgressIndicator()));
            }

            @Override
            public void cancel() {
                ImageList.cancel();
            }
        };
        String directoryName = Platform.getPlatform().getFileSystemView()
                .getSystemDisplayName(directory);
        dialog.showProgress(
                view.frame(), thread,
                locale.get("ScanningMessage", directoryName), 0, 1, true);
        Throwable failure = dialog.getThrown();
        if (failure != null) {
            throw new RuntimeException(locale.get("ScanningError"), failure);
        }

        if (view.imageList().getAllImageData().isEmpty()) {
            EventQueue.invokeLater(() -> {
                view.prepareEmptyFolderAdvice();
            });
        } else {
            view.hideEmptyFolderAdvice();
        }
    }
}
