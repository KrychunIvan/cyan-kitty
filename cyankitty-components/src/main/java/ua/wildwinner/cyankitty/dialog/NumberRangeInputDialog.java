package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.input.NumberSpinner;

/** From a number to a number, both included, from 1 up: receipts for a report. */
public class NumberRangeInputDialog extends FormDialog {

    private NumberSpinner fromInput;
    private NumberSpinner toInput;
    @Getter
    private int from = 1;
    @Getter
    private int to = 1;

    public NumberRangeInputDialog(Shell parentShell, String title) {
        super(parentShell);
        setTitle(title);
    }

    /** Before it is opened. */
    public void setRange(int from, int to) {
        this.from = from;
        this.to = to;
    }

    @Override
    protected void createInputs(Composite area) {
        Composite row = createRow(area);
        fromInput = createSpinnerInput(row, text("from"), 1, Integer.MAX_VALUE);
        toInput = createSpinnerInput(row, text("to"), 1, Integer.MAX_VALUE);
    }

    @Override
    protected void fillFields() {
        fromInput.setSelection(from);
        toInput.setSelection(to);
    }

    @Override
    protected String validate() {
        return toInput.getSelection() < fromInput.getSelection() ? reject(toInput, text("to-less-than-from")) : null;
    }

    @Override
    protected void fillOutputObject() {
        setRange(fromInput.getSelection(), toInput.getSelection());
    }
}
