package ua.wildwinner.cyankitty.dialog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.jface.window.IShellProvider;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Shell;

import java.lang.reflect.InvocationTargetException;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/** Messages and questions, from any thread: a background one waits for the answer. */
@Slf4j
public final class Messages {

    private static IShellProvider shellProvider;
    private static RelaxShell relaxShell;

    private Messages() {
    }

    /** Once, after the first window: over what to open. */
    public static void use(IShellProvider shellProvider) {
        Messages.shellProvider = shellProvider;
    }

    /** A failure hides it: it is over everything and would cover the message. */
    public static void use(RelaxShell relaxShell) {
        Messages.relaxShell = relaxShell;
    }

    /** Where it is known what has failed: the user reads the message, the cause goes to the log. */
    public static void error(Throwable cause, String message) {
        log.error(message, cause);
        hideRelaxShell();
        error(message);
    }

    /** The user reads what the exception says, and what its causes say; the log gets the trace. */
    public static void handleException(Throwable e) {
        handleException(null, e);
    }

    /** @param message goes before that of the exception */
    public static void handleException(String message, Throwable e) {
        Throwable root = unwrap(e);
        String said = Objects.toString(root.getMessage(), root.toString());
        log.error(said, e);
        hideRelaxShell();
        BoxBuilder box = box().error().ok().message(message == null ? said : message + ": " + said);
        for (Throwable cause = root.getCause(); cause != null; cause = cause.getCause()) {
            box.message(cause.getMessage());
        }
        box.open();
    }

    /** What the frameworks have wrapped. */
    private static Throwable unwrap(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && (root instanceof CompletionException
                || root instanceof InvocationTargetException || root instanceof RuntimeException)) {
            root = root.getCause();
        }

        return root;
    }

    private static void hideRelaxShell() {
        runSync(() -> {
            if (relaxShell != null && !relaxShell.getShell().isDisposed()) {
                relaxShell.hide();
            }
            return null;
        });
    }

    public static void error(String message) {
        box().error().ok().message(message).open();
    }

    public static Result warning(String message) {
        return box().warning().yes().message(message).open();
    }

    public static Result confirm(String message) {
        return box().question().ok().cancel().message(message).open();
    }

    public static void info(String message) {
        box().info().ok().message(message).open();
    }

    public static BoxBuilder box() {
        return new BoxBuilder();
    }

    private static Shell shell() {
        if (shellProvider == null) {
            throw new IllegalStateException("No window for messages, call Messages.use() after the first one");
        }

        return shellProvider.getShell();
    }

    private static <T> T runSync(Supplier<T> action) {
        AtomicReference<T> result = new AtomicReference<>();
        shell().getDisplay().syncExec(() -> result.set(action.get()));

        return result.get();
    }

    public static final class BoxBuilder {

        private final Map<Integer, String> labels = new HashMap<>();
        private int style;
        private String message = "";
        private String title;
        private int delaySeconds;
        private boolean cancelAwake;
        private boolean irreversible;

        public BoxBuilder error() {
            return style(SWT.ICON_ERROR);
        }

        public BoxBuilder warning() {
            return style(SWT.ICON_WARNING);
        }

        public BoxBuilder info() {
            return style(SWT.ICON_INFORMATION);
        }

        public BoxBuilder question() {
            return style(SWT.ICON_QUESTION);
        }

        public BoxBuilder yes() {
            return style(SWT.YES);
        }

        /** With the name of the action on the button: "Print and close". */
        public BoxBuilder yes(String label) {
            return button(SWT.YES, label);
        }

        public BoxBuilder no() {
            return style(SWT.NO);
        }

        public BoxBuilder no(String label) {
            return button(SWT.NO, label);
        }

        public BoxBuilder ok() {
            return style(SWT.OK);
        }

        public BoxBuilder ok(String label) {
            return button(SWT.OK, label);
        }

        public BoxBuilder cancel() {
            return style(SWT.CANCEL);
        }

        public BoxBuilder cancel(String label) {
            return button(SWT.CANCEL, label);
        }

        public BoxBuilder title(String title) {
            this.title = title;
            return this;
        }

        /** Another call adds a line. */
        public BoxBuilder message(String line) {
            if (line != null && !line.isEmpty()) {
                message += (message.isEmpty() ? "" : System.lineSeparator()) + line;
            }
            return this;
        }

        public BoxBuilder clearMessage() {
            message = "";
            return this;
        }

        public BoxBuilder style(int style) {
            this.style |= style;
            return this;
        }

        /** The main button is red. */
        public BoxBuilder irreversible() {
            irreversible = true;
            return this;
        }

        /** To be read first: nothing answers for so many seconds. */
        public BoxBuilder delayed(int seconds) {
            delaySeconds = seconds;
            return this;
        }

        /** The same for the main button only. */
        public BoxBuilder delayedConfirm(int seconds) {
            cancelAwake = true;
            return delayed(seconds);
        }

        public Result open() {
            int code = runSync(() -> {
                MessageDialog dialog = new MessageDialog(shell(), style, title, message, Collections.unmodifiableMap(labels));
                dialog.setIrreversible(irreversible);
                if (cancelAwake) {
                    dialog.delayedConfirm(delaySeconds);
                } else {
                    dialog.delayed(delaySeconds);
                }

                return dialog.openAndGetCode();
            });

            return new Result(code, style);
        }

        private BoxBuilder button(int code, String label) {
            labels.put(code, label);
            return style(code);
        }
    }

    @RequiredArgsConstructor
    public static final class Result {

        private final int code;
        private final int style;

        public boolean yes() {
            return code == (hasYesNo() ? SWT.YES : SWT.OK);
        }

        public boolean no() {
            return code == (hasYesNo() ? SWT.NO : SWT.CANCEL);
        }

        public boolean yesOnly() {
            return code == SWT.YES;
        }

        public boolean noOnly() {
            return code == SWT.NO;
        }

        public boolean cancel() {
            return code == SWT.CANCEL;
        }

        public int raw() {
            return code;
        }

        private boolean hasYesNo() {
            return (style & (SWT.YES | SWT.NO)) != 0;
        }
    }
}
