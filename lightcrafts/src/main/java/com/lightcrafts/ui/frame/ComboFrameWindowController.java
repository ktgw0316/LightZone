package com.lightcrafts.ui.frame;

import com.lightcrafts.image.metadata.ImageMetadata;
import com.lightcrafts.platform.Platform;
import com.lightcrafts.ui.HorizontalMouseWheelSupport;
import com.lightcrafts.ui.browser.model.ImageList;
import com.lightcrafts.ui.editor.Document;
import com.lightcrafts.model.Scale;
import com.lightcrafts.utils.Version;

import javax.swing.JComponent;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseWheelEvent;
import java.awt.event.WindowEvent;
import java.io.File;
import java.util.Collection;
import java.util.stream.Stream;

public final class ComboFrameWindowController {
    private final ComboFrameView view;
    private boolean focusPaused;

    public ComboFrameWindowController(ComboFrameView view) {
        this.view = view;
    }

    public void updateTitle() {
        if (view.document() == null) {
            updateTitleNoDoc();
        } else {
            updateTitleDoc();
        }
    }

    private void updateTitleNoDoc() {
        if (view.document() != null) {
            return;
        }
        StringBuilder title = new StringBuilder();
        File folder = view.recentFolder();
        if (folder != null) {
            title.append(Platform.getPlatform().getDisplayNameOf(folder));
            title.append(" - ");
        }
        title.append(Version.getApplicationName());
        view.frame().setTitle(title.toString());
        view.updateWindowMenus();
    }

    public void updateTitleDoc() {
        Document document = view.document();
        StringBuilder title = new StringBuilder();
        boolean dirty = document != null && document.isDirty();
        if (dirty) {
            title.append("* ");
        }
        if (document != null) {
            File file = document.getFile();
            ImageMetadata metadata = document.getMetadata();
            if (file == null) {
                file = metadata.getFile();
            }
            String name = file.getName();
            String imageName = metadata.getFile().getName();
            if (!name.equals(imageName)) {
                name = name + " [" + imageName + "]";
            }
            title.append(name);
            Scale scale = document.getScaleModel().getCurrentScale();
            title.append(" (").append(scale).append(") - ");
        }
        title.append(Version.getApplicationName());

        ComboFrame frame = view.frame();
        frame.setTitle(title.toString());
        view.updateWindowMenus();
        frame.getRootPane().putClientProperty(
                "windowModified", dirty ? Boolean.TRUE : Boolean.FALSE);
    }

    public void windowGainedFocus(WindowEvent event) {
        if (view.isFrameDisposed()) {
            return;
        }
        view.markAsLastActive();
        if (focusPaused) {
            resume();
            focusPaused = false;
        }
        view.resumeFolderMonitor();
        view.refreshTemplateControl();
    }

    public void windowLostFocus(WindowEvent event) {
        if (view.isFrameDisposed()) {
            return;
        }
        if (!focusPaused) {
            pause();
            focusPaused = true;
        }
        view.pauseFolderMonitor();
    }

    public void pause() {
        ImageList images = view.imageList();
        if (images != null) {
            images.pause();
        }
    }

    public void resume() {
        ImageList images = view.imageList();
        if (images != null) {
            images.resume();
        }
        System.gc();
    }

    public void mouseWheelMoved(MouseWheelEvent event) {
        if (event.getScrollType() == 2) {
            ComboFrame frame = view.frame();
            Collection<HorizontalMouseWheelSupport> targets =
                    view.horizontalMouseWheelTargets();
            Stream.of(targets.toArray(new HorizontalMouseWheelSupport[0]))
                    .filter(java.util.Objects::nonNull)
                    .filter(component -> isMouseWheelEventInComponent(
                            event, frame, component
                                    .getHorizontalMouseWheelSupportComponent()))
                    .findFirst()
                    .ifPresent(component -> component.horizontalMouseWheelMoved(event));
        }
    }

    private boolean isMouseWheelEventInComponent(
            MouseWheelEvent event, ComboFrame frame, JComponent component) {
        if (!component.isShowing()) {
            return false;
        }
        Point componentLocation = component.getLocationOnScreen();
        Point frameLocation = frame.getLocationOnScreen();
        Rectangle bounds = new Rectangle(
                componentLocation.x - frameLocation.x,
                componentLocation.y - frameLocation.y,
                component.getWidth(),
                component.getHeight());
        return bounds.contains(event.getPoint());
    }
}
