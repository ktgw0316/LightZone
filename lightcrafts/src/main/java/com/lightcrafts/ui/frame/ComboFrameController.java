/* Copyright (C) 2005-2011 Fabio Riccardi */

package com.lightcrafts.ui.frame;

import com.lightcrafts.app.Application;
import com.lightcrafts.app.ApplicationBrowserOperations;
import com.lightcrafts.app.ComboFrameDocumentController;
import com.lightcrafts.application.browser.BrowserSelectionStore;
import com.lightcrafts.application.document.AutoSavePreference;
import com.lightcrafts.application.document.AutoSavePrompt;
import com.lightcrafts.shell.document.PreferencesAutoSavePreference;
import com.lightcrafts.model.Scale;
import com.lightcrafts.templates.TemplateDatabase;
import com.lightcrafts.templates.TemplateKey;
import com.lightcrafts.ui.browser.folders.FolderTreeListener;
import com.lightcrafts.ui.browser.model.ImageList;
import com.lightcrafts.ui.browser.view.ImageBrowserEvent;
import com.lightcrafts.ui.browser.view.ImageBrowserListener;
import com.lightcrafts.ui.browser.view.ExternalBrowserAction;
import com.lightcrafts.ui.browser.view.TemplateProvider;
import com.lightcrafts.ui.action.ToggleAction;
import com.lightcrafts.ui.editor.*;
import com.lightcrafts.ui.editor.assoc.DocumentDatabaseListener;
import com.lightcrafts.app.other.OtherApplication;
import com.lightcrafts.ui.templates.TemplateControl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.util.List;

import static com.lightcrafts.app.Locale.LOCALE;

/** Bridges browser/editor events to focused document, browser, and UI collaborators. */
public final class ComboFrameController implements ImageBrowserListener,
        DocumentDatabaseListener, DocumentListener, ScaleListener,
        FolderTreeListener, com.lightcrafts.ui.templates.TemplateControlListener {

    private static final Logger logger =
            LoggerFactory.getLogger(ComboFrameController.class);

    private final ComboFrameView view;
    private final ComboFrameDocumentController documentController;
    private final ComboFrameBrowserController browserController;
    private final ComboFrameWindowController windowController;
    private PropertyChangeListener toolButtonListener;
    private final TemplateProvider templateProvider = new TemplateProvider() {
        @Override
        public List getTemplateActions() {
            try {
                return TemplateDatabase.getTemplateKeys();
            } catch (TemplateDatabase.TemplateException e) {
                logger.warn("Failed to load template keys", e);
                return new java.util.ArrayList();
            }
        }

        @Override
        public void applyTemplateAction(Object action, File[] targets) {
            Application.applyTemplate(
                    view.frame(), targets, (TemplateKey) action);
        }

        @Override
        public void applyTemplate(File file, File[] targets) {
            Application.applyTemplate(view.frame(), targets, file);
        }
    };
    private final ExternalBrowserAction printAction =
            new ExternalBrowserAction() {
                @Override
                public String getName() {
                    return LOCALE.get("BrowserPrintMenuItem");
                }

                @Override
                public void actionPerformed(File file, File[] files) {
                    Application.print(view.frame(), file);
                }
            };
    private final ExternalBrowserAction exportAction =
            new ExternalBrowserAction() {
                @Override
                public String getName() {
                    return LOCALE.get("BrowserExportMenuItem");
                }

                @Override
                public void actionPerformed(File file, File[] files) {
                    if (files.length == 1) {
                        Application.export(view.frame(), file);
                    } else {
                        Application.export(view.frame(), files);
                    }
                }
            };

    public ComboFrameController(
            ComboFrameView view,
            BrowserSelectionStore browserSelectionStore,
            ComboFrameWindowController windowController) {
        this.view = view;
        AutoSavePreference autoSavePreference =
                new PreferencesAutoSavePreference();
        AutoSavePrompt autoSavePrompt = new SwingAutoSavePrompt(
                view.frame(), LOCALE);
        documentController = new ComboFrameDocumentController(
                view, autoSavePreference, autoSavePrompt);
        this.windowController = windowController;
        browserController = new ComboFrameBrowserController(
                view, browserSelectionStore, windowController,
                new ApplicationBrowserOperations(view.frame()),
                LOCALE,
                documentController::closeForBrowserChange);
    }

    public TemplateProvider templateProvider() {
        return templateProvider;
    }

    public ExternalBrowserAction printAction() {
        return printAction;
    }

    public ExternalBrowserAction exportAction() {
        return exportAction;
    }

    public void setDocument(Document document) {
        Document previousDocument = view.document();
        if (previousDocument != null) {
            previousDocument.getScaleModel().removeScaleListener(this);
            previousDocument.removeDocumentListener(this);
            previousDocument.getProofAction()
                    .removePropertyChangeListener(toolButtonListener);
            toolButtonListener = null;
        }

        view.installDocumentComponents(
                document, document == null ? disabledEditorText() : null);

        if (document != null) {
            document.getScaleModel().addScaleListener(this);
            document.addDocumentListener(this);
            OtherApplication source = (OtherApplication) document.getSource();
            if (!view.isEditorVisible() || source != null) {
                view.showEditorPerspective();
            }
            toolButtonListener = new PropertyChangeListener() {
                @Override
                public void propertyChange(PropertyChangeEvent event) {
                    if (ToggleAction.TOGGLE_STATE.equals(
                            event.getPropertyName())
                            && Boolean.TRUE.equals(event.getNewValue())
                            && view.isEditorLayout()) {
                        view.ensureToolsVisible();
                    }
                }
            };
            document.getProofAction()
                    .addPropertyChangeListener(toolButtonListener);
        } else if (!view.isBrowserVisible()) {
            view.showBrowserPerspective();
        }

        view.finishDocumentUpdate();
    }

    public void dispose() {
        Document document = view.document();
        if (document != null && toolButtonListener != null) {
            document.getProofAction()
                    .removePropertyChangeListener(toolButtonListener);
            toolButtonListener = null;
        }
    }

    public void showFolder(File folder, boolean useCache) {
        browserController.showFolder(folder, useCache);
    }

    public void navigateToFolder(File folder) {
        browserController.navigateToFolder(folder);
    }

    public void saveFolder(File folder) {
        browserController.saveFolder(folder);
    }

    public static void clearFolder(File folder) {
        ComboFrameBrowserController.clearFolder(folder);
    }

    @Override
    public void selectionChanged(ImageBrowserEvent event) {
        browserController.selectionChanged(event);
    }

    @Override
    public void imageDoubleClicked(ImageBrowserEvent event) {
        File file = event.getFile();
        if (file == null) {
            return;
        }
        ComboFrame frame = view.frame();
        ComboFrame existingFrame = Application.getFrameForFile(file);
        if (existingFrame != null) {
            existingFrame.requestFocus();
            return;
        }
        documentController.closeForBrowserChange();
        if (view.document() == null) {
            Application.open(frame, file);
        }
    }

    @Override
    public void browserError(String message) {
        // The legacy frame listener intentionally has no error UI here.
    }

    public boolean closeDocument() {
        return documentController.closeDocument();
    }

    @Override
    public void folderSelectionChanged(File folder) {
        browserController.folderSelectionChanged(folder);
    }

    @Override
    public void folderDropAccepted(List<File> files, File folder) {
        browserController.folderDropAccepted(files, folder);
    }

    @Override
    public void addTemplate() {
        TemplateControl templates = view.frame().getTemplateControl();
        String namespace = templates.getNamespace();
        TemplateKey key = Application.saveTemplate(view.frame(), namespace);
        if (key != null) {
            templates.setNamespace(key.getNamespace());
        }
    }

    @Override
    public void documentChanged(Document document, boolean isDirty) {
        windowController.updateTitle();
    }

    @Override
    public void scaleChanged(Scale scale) {
        windowController.updateTitle();
    }

    @Override
    public void docFilesChanged(File imageFile) {
        browserController.docFilesChanged(imageFile);
    }

    public void initializeBrowserSelection(File folder) {
        browserController.initializeBrowserSelection(folder);
    }

    public String disabledEditorText() {
        return browserController.disabledEditorText();
    }

    public void initializeImages(File directory, boolean useCache) {
        browserController.initializeImages(directory, useCache);
    }

}
