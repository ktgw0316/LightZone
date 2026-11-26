package com.lightcrafts.ui.frame;

import com.lightcrafts.app.AbstractLayout;
import com.lightcrafts.image.ImageInfo;
import com.lightcrafts.ui.HorizontalMouseWheelSupport;
import com.lightcrafts.ui.browser.ctrls.FolderCtrl;
import com.lightcrafts.ui.browser.model.ImageList;
import com.lightcrafts.ui.browser.view.AbstractImageBrowser;
import com.lightcrafts.ui.editor.DisabledEditor;
import com.lightcrafts.ui.editor.Document;
import com.lightcrafts.ui.editor.Editor;

import java.awt.event.MouseWheelEvent;
import java.io.File;
import java.util.Collection;

public interface ComboFrameView {
    ComboFrame frame();

    Document document();

    void installDocumentComponents(Document document, String disabledText);

    void finishDocumentUpdate();

    File recentFolder();

    Editor editor();

    DisabledEditor disabledEditor();

    String disabledEditorText();

    void setImage(ImageInfo imageInfo);

    void setImageList(ImageList images);

    ImageList imageList();

    AbstractImageBrowser browser();

    void disposeBrowser();

    void prepareForFolderChange();

    void installBrowser(AbstractImageBrowser browser);

    void setRecentFolder(File folder);

    void setDisabledEditorText(String text);

    FolderCtrl folderCtrl();

    boolean isBrowserVisible();

    boolean isEditorVisible();

    boolean isEditorLayout();

    void showEditorPerspective();

    boolean showBrowserPerspective();

    void ensureToolsVisible();

    AbstractLayout currentLayout();

    void showEmptyFolderAdvice();

    void prepareEmptyFolderAdvice();

    void hideEmptyFolderAdvice();

    void updateMenus();

    String disabledEditorTextFor(ImageList images);

    void markAsLastActive();

    boolean isFrameDisposed();

    void pauseFolderMonitor();

    void resumeFolderMonitor();

    void refreshTemplateControl();

    void updateWindowMenus();

    Collection<HorizontalMouseWheelSupport> horizontalMouseWheelTargets();
}
