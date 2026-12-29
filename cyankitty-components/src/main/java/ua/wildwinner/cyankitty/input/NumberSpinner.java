package ua.wildwinner.cyankitty.input;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.*;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

/** A whole number and two buttons on the right of it, "less" and "more". Its value is always what is on the screen, kept within the limits. */
public class NumberSpinner extends Composite {

    private static final String MINUS = "\u2212";

    private final Text text;
    private final SquareButton less;
    private final SquareButton more;
    private int minimum;
    private int maximum = 100;
    private int increment = 1;
    private int last;

    public NumberSpinner(Composite parent) {
        super(parent, SWT.NONE);
        WidgetElement.setCSSClass(this, "spinner");
        setLayout(new GridLayout(5, false));
        text = new Text(this, SWT.SINGLE);
        text.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, true));
        less = step(MINUS, -1);
        more = step("+", 1);
        addListener(SWT.MouseDown, e -> text.setFocus()); // above and below the line of text
        text.addListener(SWT.Verify, e -> {
            String typed = text.getText().substring(0, e.start) + e.text + text.getText().substring(e.end);
            e.doit = typed.matches(minimum < 0 ? "-?\\d{0,9}" : "\\d{0,9}");
        });
        text.addListener(SWT.Modify, e -> changed());
        text.addListener(SWT.FocusOut, e -> setSelection(getSelection()));
        setSelection(0);
    }

    public void setMinimum(int minimum) {
        this.minimum = minimum;
        setSelection(getSelection());
    }

    public void setMaximum(int maximum) {
        this.maximum = maximum;
        setSelection(getSelection());
    }

    public void setIncrement(int increment) {
        this.increment = increment;
    }

    public int getSelection() {
        return limit(text.getText().matches("-?\\d+") ? Integer.parseInt(text.getText()) : last);
    }

    public void setSelection(int value) {
        String shown = String.valueOf(limit(value));
        if (!shown.equals(text.getText())) {
            text.setText(shown);
        }
    }

    public void addSelectionListener(SelectionListener listener) {
        addListener(SWT.Selection, new TypedListener(listener));
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        text.setEnabled(enabled);
        updateSteps();
    }

    private SquareButton step(String sign, int direction) {
        Composite divider = new Composite(this, SWT.NONE);
        WidgetElement.setCSSClass(divider, "divider");
        GridData line = new GridData(SWT.CENTER, SWT.FILL, false, true);
        line.widthHint = 1;
        line.heightHint = 1;
        divider.setLayoutData(line);
        SquareButton button = new Step(this);
        button.setText(sign);
        button.setEveryTap(true);
        button.setLayoutData(new GridData(SWT.CENTER, SWT.FILL, false, true));
        button.addListener(SWT.Selection, e -> setSelection(limit((long) getSelection() + direction * increment)));

        return button;
    }

    /** Paints its sign itself: that of a font stands lower than the middle. */
    private static class Step extends SquareButton {

        Step(Composite parent) {
            super(parent, SWT.NONE);
            WidgetElement.setCSSClass(this, "step");
        }

        @Override
        protected void drawContent(GC gc, Rectangle r) {
            gc.setFont(font);
            int length = Math.round(gc.getFontMetrics().getHeight() / 6f); // halves, so that both lines cross in the middle
            int width = Math.max(1, Math.round(length / 7f));
            int x = r.x + r.width / 2;
            int y = r.y + r.height / 2;
            gc.setAntialias(SWT.OFF);
            gc.setBackground(currentFontColor);
            gc.fillRectangle(x - length, y - width, 2 * length, 2 * width);
            if (!MINUS.equals(text)) {
                gc.fillRectangle(x - width, y - length, 2 * width, 2 * length);
            }
        }
    }

    private int limit(long value) {
        return (int) Math.max(minimum, Math.min(maximum, value));
    }

    private void changed() {
        int value = getSelection();
        updateSteps();
        if (value != last) {
            last = value;
            notifyListeners(SWT.Selection, new Event());
        }
    }

    private void updateSteps() {
        less.setEnabled(isEnabled() && getSelection() > minimum);
        more.setEnabled(isEnabled() && getSelection() < maximum);
    }
}
