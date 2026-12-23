package ua.wildwinner.cyankitty.dialog;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.ArrayDeque;
import java.util.Deque;

/** Dims a window while a dialog is over it. Dialogs of one window may be nested, so the last shade goes first. */
public class DarkPanel {

    private static final String KEY = "dark-panel";

    private final Shell parent;
    private final Deque<Shell> shades = new ArrayDeque<>();

    private DarkPanel(Shell parent) {
        this.parent = parent;
    }

    /** The one of that window. */
    public static DarkPanel of(Shell parent) {
        DarkPanel panel = (DarkPanel) parent.getData(KEY);
        if (panel == null) {
            panel = new DarkPanel(parent);
            parent.setData(KEY, panel);
        }

        return panel;
    }

    public void show() {
        Shell shade = new Shell(parent, SWT.APPLICATION_MODAL | SWT.NO_TRIM);
        shade.setBackground(Styles.color("color.shade"));
        shade.setAlpha(Styles.pixels("shade-alpha"));
        shade.setBounds(parent.getDisplay().map(parent, null, parent.getClientArea()));
        shades.push(shade);
        shade.open();
    }

    public void hide() {
        if (!shades.isEmpty()) {
            shades.pop().dispose(); // gone already when the parent is
        }
    }
}
