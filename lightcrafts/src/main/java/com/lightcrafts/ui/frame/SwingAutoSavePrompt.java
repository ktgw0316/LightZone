package com.lightcrafts.ui.frame;

import com.lightcrafts.application.document.AutoSaveChoice;
import com.lightcrafts.application.document.AutoSavePrompt;
import com.lightcrafts.ui.toolkit.UICompliance;
import com.lightcrafts.utils.LocaleUtil;

import javax.swing.Box;
import javax.swing.JLabel;
import javax.swing.JOptionPane;

public final class SwingAutoSavePrompt implements AutoSavePrompt {
    private final ComboFrame frame;
    private final LocaleUtil locale;

    public SwingAutoSavePrompt(ComboFrame frame, LocaleUtil locale) {
        this.frame = frame;
        this.locale = locale;
    }

    @Override
    public AutoSaveChoice choose(String fileName) {
        JLabel prompt = new JLabel(locale.get(
                "AutoSaveQuestion", fileName));
        Box message = Box.createVerticalBox();
        message.add(prompt);
        int option = UICompliance.showOptionDialog(
                frame,
                message,
                locale.get("AutoSaveDialogTitle"),
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.QUESTION_MESSAGE,
                null,
                new Object[] {
                        locale.get("AutoSaveSaveOption"),
                        locale.get("AutoSaveSaveAsOption"),
                        locale.get("AutoSaveCancelOption"),
                        locale.get("AutoSaveDontSaveOption")
                },
                locale.get("AutoSaveSaveOption"), 3);

        switch (option) {
            case 0:
                return AutoSaveChoice.Save;
            case 1:
                return AutoSaveChoice.SaveAs;
            case 3:
                return AutoSaveChoice.DontSave;
            case 2:
            case -1:
            default:
                return AutoSaveChoice.Cancel;
        }
    }
}
