package ua.wildwinner.cyankitty.input;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.graphics.TextLayout;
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
        int around = 2 * getInnerMarginWidth() + Styles.pixels("check-box") + Styles.pixels("gap");
        TextLayout layout = layout(wHint == SWT.DEFAULT ? SWT.DEFAULT : wHint - around);
        Rectangle text = layout.getBounds();
        layout.dispose();
        int width = around + text.width;
        int height = Math.max(getMinSize().y, 2 * getInnerMarginHeight() + Math.max(text.height, Styles.pixels("check-box")));

        return new Point(wHint == SWT.DEFAULT ? Math.max(getMinSize().x, width) : wHint, hHint == SWT.DEFAULT ? height : hHint);
    }

    /** The text, in several lines when there is no room for one. */
    private TextLayout layout(int width) {
        TextLayout layout = new TextLayout(getDisplay());
        layout.setFont(font);
        layout.setText(getText());
        layout.setWidth(width == SWT.DEFAULT ? SWT.DEFAULT : Math.max(1, width));

        return layout;
    }

    @Override
    protected void drawContent(GC gc, Rectangle area) {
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
            gc.setForeground(Styles.color(enabled ? "color.border" : "color.disabled-border"));
            gc.setLineWidth(Styles.pixels("check-box-border"));
            gc.drawRoundRectangle(x, y, size - 1, size - 1, arc, arc);
        }
        gc.setForeground(getCurrentColors()[3]);
        int left = x + size + Styles.pixels("gap");
        TextLayout layout = layout(area.width - left - getInnerMarginWidth());
        layout.draw(gc, left, (area.height - layout.getBounds().height) / 2);
        layout.dispose();
    }
}
