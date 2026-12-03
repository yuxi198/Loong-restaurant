package edu.cjlu.loong;

import edu.cjlu.loong.ui.swing.UiLanguage;
import org.junit.Test;

import javax.swing.UIManager;
import java.util.Locale;

import static org.junit.Assert.assertEquals;

/**
 * The application is written in English, so the Swing dialogs must be too. Without this the buttons
 * follow the machine locale and a Chinese Windows shows 确定 / 取消 inside an English screen.
 */
public class UiLanguageTest {

    @Test
    public void dialogButtonsAreEnglishEvenOnAChineseMachine() {
        Locale previous = Locale.getDefault();
        try {
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);

            UiLanguage.useEnglish();

            assertEquals("OK", UIManager.getString("OptionPane.okButtonText"));
            assertEquals("Cancel", UIManager.getString("OptionPane.cancelButtonText"));
            assertEquals("Input", UIManager.getString("OptionPane.inputDialogTitle"));
        } finally {
            Locale.setDefault(previous);
        }
    }
}
