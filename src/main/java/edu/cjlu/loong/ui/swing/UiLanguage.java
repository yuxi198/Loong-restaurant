package edu.cjlu.loong.ui.swing;

import java.util.Locale;

/**
 * Keeps the interface language consistent with the text the application itself shows.
 *
 * <p>Swing builds the buttons of a dialog from the JVM's default locale. On a Chinese Windows the
 * "New dish" form would therefore show 确定 / 取消 under an otherwise English interface, and the
 * price prompt would be titled 输入. Forcing the locale before the first component is created makes
 * every dialog use the English strings, without having to pass explicit button labels to each one.
 */
public final class UiLanguage {

    private UiLanguage() {
    }

    public static void useEnglish() {
        Locale.setDefault(Locale.ENGLISH);
    }
}
