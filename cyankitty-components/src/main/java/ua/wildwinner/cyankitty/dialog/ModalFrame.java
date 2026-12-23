package ua.wildwinner.cyankitty.dialog;

import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.RowData;
import org.eclipse.swt.layout.RowLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A set of actions from different places, plugins as well: buttons as wide as the longest of them, as many in a line as fit. */
public class ModalFrame extends FormDialog {

    private final List<Consumer<Composite>> contentCreators = new ArrayList<>();
    private Composite operations;

    public ModalFrame(Shell parentShell, String title) {
        super(parentShell);
        setTitle(title);
    }

    public void addControl(Consumer<Composite> creator) {
        contentCreators.add(creator);
    }

    @Override
    protected void configureShell(Shell newShell) {
        super.configureShell(newShell);
        WidgetElement.setCSSClass(newShell, "dialog styled");
    }

    @Override
    protected void createInputs(Composite area) {
        operations = place(new Composite(area, SWT.NONE));
        operations.setLayout(new RowLayout(SWT.HORIZONTAL));
        WidgetElement.setCSSClass(operations, "operations");
        contentCreators.forEach(creator -> creator.accept(operations));
        for (Control button : operations.getChildren()) {
            WidgetElement.setCSSClass(button, "operation");
        }
    }

    /** Measured with the fonts of the sheet. */
    @Override
    protected void applyStyles(Shell shell) {
        super.applyStyles(shell);
        int width = 0;
        int height = 0;
        for (Control button : operations.getChildren()) {
            width = Math.max(width, button.computeSize(SWT.DEFAULT, SWT.DEFAULT, true).x);
            height = Math.max(height, button.computeSize(SWT.DEFAULT, SWT.DEFAULT, true).y);
        }
        width = Math.min(width, getWidth() - 2 * Styles.pixels("dialog-side"));
        for (Control button : operations.getChildren()) {
            button.setLayoutData(new RowData(width, height));
        }
    }

    /** Nothing to agree to, only to leave. */
    @Override
    protected void createFooterButtons(Composite footer) {
        SquareButton close = createFooterButton(footer, IDialogConstants.CANCEL_ID, text("close"), false);
        close.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));
    }
}
