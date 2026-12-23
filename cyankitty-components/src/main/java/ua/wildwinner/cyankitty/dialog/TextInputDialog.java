package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

/** One line of text; OK stays off until it matches the pattern. */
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
    public void create() {
        super.create();
        text.addModifyListener(e -> refreshOk());
        refreshOk();
    }

    private void refreshOk() {
        getFooterButton(IDialogConstants.OK_ID).setEnabled(input().matches(accepted));
    }

    private String input() {
        return text.getText().trim();
    }

    @Override
    protected void fillOutputObject() {
        value = input();
    }
}
