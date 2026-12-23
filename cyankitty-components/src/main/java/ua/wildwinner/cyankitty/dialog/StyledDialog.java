package ua.wildwinner.cyankitty.dialog;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;

/** Not a form: grey all over, a larger title, the content on white cards. */
public class StyledDialog extends FormDialog {

    public StyledDialog(Shell parentShell) {
        super(parentShell);
    }

    @Override
    protected void configureShell(Shell newShell) {
        super.configureShell(newShell);
        WidgetElement.setCSSClass(newShell, "dialog styled");
    }

    /** A white card. Whatever is made inside with the methods of the dialog stands one under another. */
    protected Composite createBox(Composite area) {
        return createContainer(area, "box");
    }
}
