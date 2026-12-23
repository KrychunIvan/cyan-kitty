package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.input.DateEntry;

import java.time.LocalDate;

/** From a date to a date, both included. From the first day of this month to today at first. */
public class DateRangeInputDialog extends FormDialog {

    private DateEntry fromInput;
    private DateEntry toInput;
    @Getter
    private LocalDate from = LocalDate.now().withDayOfMonth(1);
    @Getter
    private LocalDate to = LocalDate.now();

    public DateRangeInputDialog(Shell parentShell, String title) {
        super(parentShell);
        setTitle(title);
    }

    /** Before it is opened. */
    public void setRange(LocalDate from, LocalDate to) {
        this.from = from;
        this.to = to;
    }

    @Override
    protected void createInputs(Composite area) {
        Composite row = createRow(area);
        fromInput = createDateInput(row, text("from"));
        toInput = createDateInput(row, text("to"));
    }

    @Override
    protected void fillFields() {
        fromInput.setDate(from);
        toInput.setDate(to);
    }

    @Override
    protected String validate() {
        return toInput.getDate().isBefore(fromInput.getDate()) ? reject(toInput, text("to-before-from")) : null;
    }

    @Override
    protected void fillOutputObject() {
        setRange(fromInput.getDate(), toInput.getDate());
    }
}
