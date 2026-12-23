package ua.wildwinner.cyankitty.input;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.theme.Styles;

/** A box with a tick and a text, pressed anywhere. The native box does not grow with the finger. */
public class CheckBox extends SquareButton {

    private boolean checked;

    public CheckBox(Composite parent, String text) {
        super(parent, SWT.NONE);
        setText(text);
    }

    @Override
    public boolean getSelection() {
        return checked;
    }

    /** Works on a disabled one too, like the native. */
    @Override
    public void setSelection(boolean selected) {
        checked = selected;
        redraw();
    }

    @Override
    protected void doButtonClicked() {
        setSelection(!checked);
        super.doButtonClicked();
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed) {
        GC gc = new GC(this);
        gc.setAdvanced(true); // as it is drawn
        gc.setFont(font);
        Point text = gc.textExtent(getText());
        gc.dispose();
        int width = 2 * getInnerMarginWidth() + Styles.pixels("check-box") + Styles.pixels("gap") + text.x;
        int height = Math.max(getMinSize().y, 2 * getInnerMarginHeight() + Math.max(text.y, Styles.pixels("check-box")));

        return new Point(wHint == SWT.DEFAULT ? Math.max(getMinSize().x, width) : wHint, hHint == SWT.DEFAULT ? height : hHint);
    }

    @Override
    protected void drawContent(GC gc, Rectangle area) {
        gc.setFont(font);
        int size = Styles.pixels("check-box");
        int x = getInnerMarginWidth();
        int y = (area.height - size) / 2;
        int arc = size / 4;
        boolean enabled = isEnabled();
        if (checked) {
            gc.setBackground(Styles.color(enabled ? "color.accent" : "color.on-disabled"));
            gc.fillRoundRectangle(x, y, size, size, arc, arc);
            gc.setForeground(Styles.color("color.on-accent"));
            gc.setLineWidth(Math.max(2, size / 8));
            gc.drawPolyline(new int[]{x + size / 4, y + size / 2, x + size * 7 / 16, y + size * 11 / 16, x + size * 3 / 4, y + size * 5 / 16});
        } else {
            gc.setForeground(Styles.color(enabled ? "color.border" : "color.disabled"));
            gc.setLineWidth(Styles.pixels("check-box-border"));
            gc.drawRoundRectangle(x, y, size - 1, size - 1, arc, arc);
        }
        gc.setForeground(getCurrentColors()[3]);
        gc.drawString(getText(), x + size + Styles.pixels("gap"), (area.height - gc.getFontMetrics().getHeight()) / 2, true);
    }
}
