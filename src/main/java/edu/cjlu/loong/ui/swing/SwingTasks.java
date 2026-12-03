package edu.cjlu.loong.ui.swing;

import javax.swing.JOptionPane;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.io.UncheckedIOException;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Helpers shared by the screens.
 *
 * <p>The application holds a single database connection, so every storage call must be serialised
 * and must stay off the event dispatch thread. Each screen therefore submits its work through
 * {@link #run(Component, Callable, Consumer)} and receives the result back on the event thread.
 */
final class SwingTasks {

    private SwingTasks() {
    }

    static <T> void run(Component owner, Callable<T> work, Consumer<T> onSuccess) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                try {
                    onSuccess.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException e) {
                    showError(owner, e.getCause());
                }
            }
        }.execute();
    }

    static void showError(Component owner, Throwable failure) {
        JOptionPane.showMessageDialog(owner, messageOf(failure), "Cannot complete the action",
                JOptionPane.ERROR_MESSAGE);
    }

    /** Unwraps the layers Swing and the service add, so the user sees the business message. */
    static String messageOf(Throwable failure) {
        Throwable cause = failure;
        while (cause != null && (cause instanceof UncheckedIOException || cause instanceof ExecutionException)) {
            cause = cause.getCause();
        }
        return cause == null || cause.getMessage() == null ? "Unexpected error." : cause.getMessage();
    }
}
