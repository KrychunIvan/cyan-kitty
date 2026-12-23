package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import lombok.Setter;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

/** One number within limits. */
public abstract class NumericInputDialog<T extends Number & Comparable<T>> extends FormDialog {

    private final String label;
    protected Text input;
    @Setter
    private T min;
    @Setter
    private T max;
    @Setter
    private T initValue;
    @Getter
    private T result;

    protected NumericInputDialog(Shell parentShell, String title, String label) {
        super(parentShell);
        setTitle(title);
        this.label = label;
    }

    /** Whether so much of a number may stand in the input while it is being typed. */
    protected abstract boolean isValidInput(String text);

    /** Null when it is not a number yet. */
    protected abstract T parse(String text);

    @Override
    protected void createInputs(Composite area) {
        input = createTextInput(area, label, SWT.RIGHT);
        input.addListener(SWT.Verify, e -> {
            String typed = input.getText().substring(0, e.start) + e.text + input.getText().substring(e.end);
            e.doit = typed.isEmpty() || isValidInput(typed);
        });
        input.addListener(SWT.FocusIn, e -> input.selectAll());
    }

    @Override
    protected void fillFields() {
        input.setText(initValue == null ? "" : initValue.toString());
    }

    @Override
    protected String validate() {
        T value = parse(input.getText());
        if (value == null) {
            return reject(input, text("no-number"));
        }
        if (min != null && value.compareTo(min) < 0) {
            return reject(input, text("too-small") + " " + min);
        }
        if (max != null && value.compareTo(max) > 0) {
            return reject(input, text("too-big") + " " + max);
        }

        return null;
    }

    @Override
    protected void fillOutputObject() {
        result = parse(input.getText());
    }
}
