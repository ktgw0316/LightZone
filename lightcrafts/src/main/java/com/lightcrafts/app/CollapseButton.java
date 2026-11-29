/* Copyright (C) 2005-2011 Fabio Riccardi */

package com.lightcrafts.app;

import com.lightcrafts.ui.browser.view.BrowserFactory;
import com.lightcrafts.ui.frame.ComboFrameBrowserController;
import com.lightcrafts.ui.toolkit.CoolToggleButton;
import com.lightcrafts.ui.toolkit.IconFactory;

import javax.swing.*;
import java.awt.event.ItemEvent;

import static com.lightcrafts.app.Locale.LOCALE;

public class CollapseButton extends CoolToggleButton {

    private final static String CollapseToolTip =
        LOCALE.get("CollapseButtonCollapseToolTip");
    private final static String ExpandToolTip =
        LOCALE.get("CollapseButtonExpandToolTip");

    private final static Icon CollapseIcon =
        IconFactory.createInvertedIcon(UndoButton.class, "unstacked.png");
    private final static Icon ExpandIcon =
        IconFactory.createInvertedIcon(UndoButton.class, "stacked.png");

    public CollapseButton(final ComboFrameBrowserController browserController) {
        // Initialize collapsed
        setIcon(CollapseIcon);
        setToolTipText(CollapseToolTip);

        if (BrowserFactory.isDefaultCollapsed()) {
            setSelected(true);
            setToolTipText(ExpandToolTip);
        }
        addItemListener(event -> {
            if (event.getStateChange() == ItemEvent.SELECTED) {
                browserController.collapse();
                CollapseButton.this.setIcon(ExpandIcon);
                setToolTipText(ExpandToolTip);
            }
            else {
                browserController.expand();
                CollapseButton.this.setIcon(ExpandIcon);
                setToolTipText(CollapseToolTip);
            }
        });
        setEnabled(true);
    }
}
