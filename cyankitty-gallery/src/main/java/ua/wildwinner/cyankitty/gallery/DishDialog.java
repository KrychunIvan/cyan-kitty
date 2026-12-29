package ua.wildwinner.cyankitty.gallery;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import ua.wildwinner.cyankitty.dialog.FormDialog;
import ua.wildwinner.cyankitty.input.CheckBox;
import ua.wildwinner.cyankitty.input.DateEntry;
import ua.wildwinner.cyankitty.input.DropDownViewer;
import ua.wildwinner.cyankitty.support.LabelProviderAdapter;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.web.WebDateEntry;

import java.util.Arrays;

/** A form of two columns with an input of every kind. */
class DishDialog extends FormDialog {

    private Text price;
    private DropDownViewer<String> group;
    private CheckBox register;
    private String saved;

    DishDialog(Shell parent) {
        super(parent);
        setTitle("Dish: Fish & chips");
    }

    String getSaved() {
        return saved;
    }

    @Override
    protected int getWidth() {
        return Styles.pixels("dialog-wide");
    }

    @Override
    protected DateEntry newDateEntry(Composite parent) {
        return new WebDateEntry(parent);
    }

    @Override
    protected void createInputs(Composite area) {
        Composite columns = createRow(area);
        Composite left = createColumn(columns);
        createHeading(left, "Dish");
        Composite numbers = createRow(left);
        createTextInput(numbers, "Code").setText("1047");
        price = createTextInput(numbers, "Price", SWT.RIGHT);
        createTextInput(left, "Name").setText("Fish & chips");
        group = createComboViewer(left, "Group", new String[]{"Soups", "On the fire", "Fish", "Salads"}, new LabelProviderAdapter<>(), null);
        createMultilineTextInput(left, "Note", 2);

        Composite right = createColumn(columns);
        createHeading(right, "Register and taxes");
        Composite taxes = createRow(right);
        createComboViewer(taxes, "Tax group", new String[]{"None", "A", "B", "C", "D"}, new LabelProviderAdapter<>(), null).setValue("A");
        createDateInput(taxes, "On sale from");
        createSpinnerInput(right, "Portions left", 0, 99);
        register = createCheckButtonInput(right, "Through the register");
        createCheckButtonInput(right, "Excise stamp").setEnabled(false);
        createRadioButtons(right, "Sold", Arrays.asList("By piece", "By weight", "By glass"), new LabelProviderAdapter<>())
                .setSelection("By piece");
    }

    @Override
    protected void fillFields() {
        price.setText("130,0o");
        group.setValue("Fish");
        register.setSelection(true);
    }

    @Override
    protected String validate() {
        return price.getText().matches("\\d+\\.\\d\\d") ? null : reject(price, "The price is a number, like 130.00");
    }

    @Override
    protected void fillOutputObject() {
        saved = price.getText();
    }
}
