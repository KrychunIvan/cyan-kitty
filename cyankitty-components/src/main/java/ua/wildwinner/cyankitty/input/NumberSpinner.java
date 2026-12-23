package ua.wildwinner.cyankitty.input;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionListener;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.*;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

/** A whole number between two big buttons. Its value is always what is on the screen, kept within the limits. */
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
        setLayout(new GridLayout(3, false));
        less = step(MINUS, -1);
        text = new Text(this, SWT.SINGLE | SWT.CENTER);
        text.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, true));
        more = step("+", 1);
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
        SquareButton button = new SquareButton(this, SWT.NONE);
        WidgetElement.setCSSClass(button, "on-card");
        button.setText(sign);
        button.setLayoutData(new GridData(SWT.CENTER, SWT.FILL, false, true));
        button.addListener(SWT.Selection, e -> setSelection(limit((long) getSelection() + direction * increment)));

        return button;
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
