package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

/** One line of text; it is saved only when it matches the pattern. */
public class TextInputDialog extends FormDialog {

    private final String label;
    private final String accepted;
    private Text text;
    @Getter
    private String value = "";

    public TextInputDialog(Shell parentShell, String title, String label, String accepted) {
        super(parentShell);
        setTitle(title);
        this.label = label;
        this.accepted = accepted;
    }

    /** What to start from. */
    public void setValue(String value) {
        this.value = value;
    }

    @Override
    protected void createInputs(Composite area) {
        text = createTextInput(area, label);
    }

    @Override
    protected void fillFields() {
        text.setText(value);
    }

    @Override
    protected String validate() {
        return input().matches(accepted) ? null : reject(text, text(input().isEmpty() ? "empty" : "no-match"));
    }

    private String input() {
        return text.getText().trim();
    }

    @Override
    protected void fillOutputObject() {
        value = input();
    }
}
