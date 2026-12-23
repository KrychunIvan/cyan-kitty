package ua.wildwinner.cyankitty.dialog;

import org.eclipse.swt.widgets.Shell;

/** Takes a comma for a point: which of them is on the numeric pad depends on the language of the keyboard. */
public class DoubleInputDialog extends NumericInputDialog<Double> {

    public DoubleInputDialog(Shell parentShell, String title, String label) {
        super(parentShell, title, label);
    }

    @Override
    protected boolean isValidInput(String text) {
        return text.matches("\\d*[.,]?\\d*");
    }

    @Override
    protected Double parse(String text) {
        return text.matches(".*\\d.*") ? Double.valueOf(text.replace(',', '.')) : null;
    }
}
