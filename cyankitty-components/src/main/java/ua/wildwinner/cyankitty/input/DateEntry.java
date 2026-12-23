package ua.wildwinner.cyankitty.input;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.*;
import ua.wildwinner.cyankitty.theme.Styles;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** A date; choosing another opens the calendar of the system. */
public class DateEntry extends Picker {

    private static final DateTimeFormatter SHOWN = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private LocalDate date = LocalDate.now();
    private DateTime calendar;

    public DateEntry(Composite parent) {
        super(parent);
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
        redraw();
    }

    @Override
    public String getText() {
        return date == null ? "" : SHOWN.format(date);
    }

    /** The choice of the user, with an event. */
    protected void pick(LocalDate picked) {
        setDate(picked);
        notifyListeners(SWT.Selection, new Event());
    }

    @Override
    void fill(Shell popup) {
        if (calendar == null || calendar.isDisposed()) {
            popup.setLayout(new FillLayout());
            calendar = new DateTime(popup, SWT.CALENDAR | SWT.BORDER);
            calendar.addListener(SWT.Selection, e -> pick(
                    LocalDate.of(calendar.getYear(), calendar.getMonth() + 1, calendar.getDay())));
            calendar.addListener(SWT.DefaultSelection, e -> close()); // a double click
        }
        calendar.setFont(Styles.font("font", "text.body"));
        LocalDate shown = date == null ? LocalDate.now() : date;
        calendar.setDate(shown.getYear(), shown.getMonthValue() - 1, shown.getDayOfMonth());
        popup.pack();
    }
}
