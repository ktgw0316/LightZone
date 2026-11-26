package com.lightcrafts.app;

import com.lightcrafts.application.document.AutoSaveChoice;
import com.lightcrafts.application.document.AutoSavePreference;
import com.lightcrafts.application.document.AutoSavePrompt;
import com.lightcrafts.application.document.SaveResult;
import com.lightcrafts.ui.editor.Document;
import com.lightcrafts.ui.export.SaveOptions;
import com.lightcrafts.ui.frame.ComboFrameView;

public final class ComboFrameDocumentController {
    private final ComboFrameView view;
    private final AutoSavePreference autoSavePreference;
    private final AutoSavePrompt autoSavePrompt;

    public ComboFrameDocumentController(
            ComboFrameView view,
            AutoSavePreference autoSavePreference,
            AutoSavePrompt autoSavePrompt) {
        this.view = view;
        this.autoSavePreference = autoSavePreference;
        this.autoSavePrompt = autoSavePrompt;
    }

    public void closeForBrowserChange() {
        Document document = view.document();
        if (document == null) {
            return;
        }
        SaveResult saved = document.isDirty() ? autoSave() : SaveResult.Saved;
        if (saved == SaveResult.Saved || saved == SaveResult.DontSave) {
            Application.closeDocument(view.frame());
        }
    }

    public boolean closeDocument() {
        if (view.document() == null) {
            return true;
        }
        SaveResult saved = autoSave();
        switch (saved) {
            case Saved:
            case DontSave:
                Application.closeDocument(view.frame());
                break;
            case CouldntSave:
                switch (Application.saveAs(view.frame())) {
                    case Saved:
                    case DontSave:
                        return true;
                    case CouldntSave:
                    case Cancelled:
                        return false;
                }
            case Cancelled:
                return false;
        }
        return true;
    }

    private SaveResult autoSave() {
        SaveResult result = SaveResult.Saved;
        Document document = view.document();
        if (document != null && document.isDirty()) {
            SaveOptions options = document.getSaveOptions();
            if (options == null) {
                if (OtherApplicationShim.shouldSaveDirectly(document)) {
                    options = OtherApplicationShim.createExportOptions(document);
                } else {
                    options = Application.getSaveOptions(document);
                }
            }
            if (autoSavePreference.isEnabled()) {
                document.setSaveOptions(options);
                result = Application.save(view.frame())
                        ? SaveResult.Saved : SaveResult.CouldntSave;
            } else {
                switch (autoSavePrompt.choose(options.getFile().getName())) {
                    case Save:
                        document.setSaveOptions(options);
                        result = Application.save(view.frame())
                                ? SaveResult.Saved : SaveResult.CouldntSave;
                        break;
                    case SaveAs:
                        result = Application.saveAs(view.frame());
                        break;
                    case Cancel:
                        result = SaveResult.Cancelled;
                        break;
                    case DontSave:
                        Application.closeDocumentForce(view.frame());
                        result = SaveResult.DontSave;
                        break;
                }
            }
        }
        return result;
    }
}
