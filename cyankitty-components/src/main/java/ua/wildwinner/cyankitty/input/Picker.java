package ua.wildwinner.cyankitty.input;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.*;
import ua.wildwinner.cyankitty.support.WindowShadow;

/** Shows the chosen value and an arrow; a tap, Space or the down key opens a window to choose another. */
abstract class Picker extends Canvas {

    /** The tap that took the focus from the window also reaches the picker: it must not open it again. */
    private static final int SAME_TAP_MS = 300;

    private Shell popup;
    private long closedAt;

    Picker(Composite parent) {
        super(parent, SWT.DOUBLE_BUFFERED);
        WidgetElement.setCSSClass(this, "picker"); // subclasses of a program have names of their own
        addListener(SWT.Paint, e -> paint(e.gc));
        addListener(SWT.Resize, e -> redraw());
        addListener(SWT.MouseUp, e -> {
            if (e.button == 1 && getClientArea().contains(e.x, e.y)) {
                setFocus();
                toggle();
            }
        });
        addListener(SWT.KeyDown, e -> {
            if (e.character == ' ' || e.keyCode == SWT.ARROW_DOWN) {
                toggle();
            }
        });
        addListener(SWT.Traverse, e -> e.doit = true); // with a key listener a canvas keeps Tab, Esc and Enter to itself
    }

    /** The chosen value, "" when there is none. */
    public abstract String getText();

    /** Fills the window and gives it a size. */
    abstract void fill(Shell popup);

    /** When there is less room than that. What cannot be scrolled stays as it is and covers the field. */
    void shrink(Shell popup, int height) {
    }

    protected void toggle() {
        if (popup != null && !popup.isDisposed() && popup.isVisible()) {
            close();
        } else if (isEnabled() && System.currentTimeMillis() - closedAt > SAME_TAP_MS) {
            open();
        }
    }

    private void open() {
        if (popup == null || popup.isDisposed()) {
            popup = newPopup();
        }
        fill(popup);
        Rectangle screen = getMonitor().getClientArea();
        Rectangle field = getDisplay().map(getParent(), null, getParent() instanceof Field ? ((Field) getParent()).getFrame() : getBounds());
        int below = screen.y + screen.height - field.y - field.height;
        int above = field.y - screen.y;
        boolean down = popup.getSize().y <= below || below >= above;
        if (popup.getSize().y > Math.max(below, above)) {
            shrink(popup, Math.max(below, above));
        }
        Point size = popup.getSize();
        int lowest = screen.y + screen.height - size.y;
        popup.setLocation(field.x, Math.max(screen.y, Math.min(lowest, down ? field.y + field.height : field.y - size.y)));
        popup.open();
    }

    Shell newPopup() {
        Shell shell = new Shell(getShell(), SWT.NO_TRIM | SWT.ON_TOP);
        WindowShadow.add(shell);
        shell.addListener(SWT.Deactivate, e -> shell.getDisplay().asyncExec(this::close));
        shell.addListener(SWT.Traverse, e -> { // Esc would dispose the window
            if (e.detail == SWT.TRAVERSE_ESCAPE) {
                e.doit = false;
                close();
            }
        });
        addListener(SWT.Dispose, e -> shell.dispose());

        return shell;
    }

    void close() {
        if (popup != null && !popup.isDisposed() && popup.isVisible()) {
            closedAt = System.currentTimeMillis();
            popup.setVisible(false);
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        redraw();
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed) {
        GC gc = new GC(this);
        Point text = gc.textExtent(getText());
        gc.dispose();

        return new Point(wHint == SWT.DEFAULT ? text.x + 3 * text.y : wHint, hHint == SWT.DEFAULT ? text.y : hHint);
    }

    /** The arrow and the margins are measured by the text. */
    private void paint(GC gc) {
        Rectangle area = getClientArea();
        int line = gc.getFontMetrics().getHeight();
        int margin = line / 3;
        gc.setAlpha(isEnabled() ? 255 : 128);
        gc.setClipping(margin, 0, Math.max(0, area.width - line - 2 * margin), area.height);
        gc.drawText(getText(), margin, (area.height - line) / 2, SWT.DRAW_TRANSPARENT);
        gc.setClipping((Rectangle) null);
        int half = line / 4;
        int x = area.width - margin - line / 2;
        int y = (area.height - half) / 2;
        gc.setAntialias(SWT.ON);
        gc.setLineWidth(Math.max(1, line / 12));
        gc.drawPolyline(new int[]{x - half, y, x, y + half, x + half, y});
    }
}
