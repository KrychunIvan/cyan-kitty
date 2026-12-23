package ua.wildwinner.cyankitty.dialog;

import org.eclipse.swt.widgets.Shell;

public class IntegerInputDialog extends NumericInputDialog<Integer> {

    public IntegerInputDialog(Shell parentShell, String title, String label) {
        super(parentShell, title, label);
    }

    @Override
    protected boolean isValidInput(String text) {
        return text.matches("\\d{1,9}");
    }

    @Override
    protected Integer parse(String text) {
        return text.isEmpty() ? null : Integer.valueOf(text);
    }
}
