package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.jface.viewers.ILabelProvider;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.printing.PrintDialog;
import org.eclipse.swt.printing.PrinterData;
import org.eclipse.swt.widgets.*;
import ua.wildwinner.cyankitty.input.*;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.support.LabelProviderAdapter;
import ua.wildwinner.cyankitty.support.ModelComparator;
import ua.wildwinner.cyankitty.support.SelectionAdapterFactory;
import ua.wildwinner.cyankitty.support.TouchKeyboardArea;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.support.WindowShadow;
import ua.wildwinner.cyankitty.toast.Toasts;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

/**
 * The frame of every dialog: a title, inputs one under another, a bar of buttons with the main one on the right.
 * What is behind is dimmed. Esc cancels, Enter presses the main button. It makes way for the touch keyboard of Windows.
 * <pre>
 * class DishDialog extends FormDialog {
 *     protected void createInputs(Composite area) {
 *         Composite row = createRow(area);
 *         code = createTextInput(row, "Code");
 *         price = createTextInput(row, "Price");
 *         byWeight = createCheckButtonInput(area, "Sold by weight");
 *     }
 *
 *     protected String validate() {
 *         return isNumber(price.getText()) ? null : reject(price, "The price is a number, like 130.00");
 *     }
 * }
 * </pre>
 * The looks are in the sheet, under the class "dialog" of the window.
 */
@Slf4j
public class FormDialog extends Dialog {

    /** What {@link #validate} returns when the user has already been told. */
    protected static final String REJECTED = "";

    private static final int CHOICE_COLUMNS = 3;
    private static final int KEYBOARD_CHECK_MS = 200;

    private final Map<Integer, SquareButton> barButtons = new HashMap<>();
    private final List<Runnable> afterStyles = new ArrayList<>();
    @Getter
    @Setter
    private String addingTitle;
    @Getter
    @Setter
    private String editingTitle;
    protected Composite area;
    protected Label title;
    private ScrolledComposite scroll;
    private Rectangle keyboard = new Rectangle(0, 0, 0, 0);

    public FormDialog(Shell parentShell) {
        super(parentShell);
        setBlockOnOpen(true);
    }

    public void setTitle(String title) {
        this.addingTitle = title;
        this.editingTitle = title;
    }

    /** Which of the two titles to show. */
    protected boolean isEditing() {
        return false;
    }

    /** Above the buttons. Containers for more than one input in a line are {@link #createRow} and {@link #createColumn}. */
    protected void createInputs(Composite area) {
    }

    /** Before the dialog is shown. */
    protected void fillFields() {
    }

    /** Null when all is well, else what is wrong. For one field use {@link #reject}. */
    protected String validate() {
        return null;
    }

    /** After {@link #validate}, before the dialog is closed. */
    protected void fillOutputObject() {
    }

    /** The sheet of the library. A program with styles of its own applies them here. */
    protected void applyStyles(Shell shell) {
        Styles.apply(shell);
    }

    /** Cancel and the main button. */
    protected void createFooterButtons(Composite footer) {
        createFooterButton(footer, IDialogConstants.CANCEL_ID, text("cancel"), false);
        createFooterButton(footer, IDialogConstants.OK_ID, text("ok"), true);
    }

    /** The widest a dialog gets; "dialog-wide" is for a form of two columns. */
    protected int getWidth() {
        return Styles.pixels("dialog-width");
    }

    protected String resolveTitle() {
        String shown = isEditing() ? editingTitle : addingTitle;
        if (shown == null) {
            log.warn("{} has no title", getClass().getName());
            return "";
        }

        return shown;
    }

    protected String text(String key) {
        return ResourceBundle.getBundle("ua.wildwinner.cyankitty.dialog.messages").getString(key);
    }

    /** Shows the message under the input and puts the cursor there. Return it from {@link #validate}. */
    protected String reject(Control input, String message) {
        Field field = Field.of(input);
        if (field == null) {
            return message;
        }
        field.setError(message);
        fitHeight();
        scroll.showControl(field);
        input.setFocus();
        if (input instanceof Text) {
            ((Text) input).selectAll(); // the next scan or key replaces what is wrong
        }

        return REJECTED;
    }

    public Text createTextInput(Composite area, String title) {
        return createTextInput(area, title, SWT.NONE);
    }

    /** @param style of a text: SWT.PASSWORD, SWT.READ_ONLY, SWT.RIGHT */
    public Text createTextInput(Composite area, String title, int style) {
        return new Text(createField(area, title), SWT.SINGLE | style);
    }

    public Text createMultilineTextInput(Composite area, String title, int lines) {
        Field field = createField(area, title);
        field.setLines(lines);

        Text text = new Text(field, SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
        Listener bar = e -> text.getVerticalBar().setVisible(text.getLineCount() > lines);
        text.addListener(SWT.Modify, bar);
        text.addListener(SWT.Resize, bar);

        return text;
    }

    public <T> DropDownViewer<T> createComboInput(Composite area, String title) {
        DropDownViewer<T> viewer = new DropDownViewer<>(createField(area, title));
        viewer.setContentProvider(ArrayContentProvider.getInstance());

        return viewer;
    }

    protected <T> DropDownViewer<T> createComboViewer(Composite area, String title, T[] items,
                                                      ILabelProvider labelProvider, ViewerComparator viewerComparator) {
        DropDownViewer<T> viewer = createComboInput(area, title);
        viewer.setLabelProvider(labelProvider);
        if (viewerComparator != null) {
            viewer.setComparator(viewerComparator);
        }
        viewer.setInput(items);

        return viewer;
    }

    protected DropDownViewer<Integer> createIntegersComboViewer(Composite area, String title, Integer[] items) {
        return createComboViewer(area, title, items, new LabelProviderAdapter<>(), new ModelComparator<>(Comparator.<Integer>naturalOrder()));
    }

    /** All the choices in sight, as buttons. */
    protected <T> RadioButtons<T> createRadioButtons(Composite area, String title, List<T> items, ILabelProvider labelProvider) {
        return new RadioButtons<>(createFrameless(area, title), CHOICE_COLUMNS, items, labelProvider);
    }

    public CheckBox createCheckButtonInput(Composite area, String title) {
        Field field = createFrameless(area, "");
        if (field.getLayoutData() instanceof GridData) {
            ((GridData) field.getLayoutData()).verticalAlignment = SWT.END; // level with the frames of a row
        }

        return new CheckBox(field, title); // its text is a part of what is pressed
    }

    public NumberSpinner createSpinnerInput(Composite area, String title, int min, int max) {
        NumberSpinner spinner = new NumberSpinner(createField(area, title));
        spinner.setMaximum(max);
        spinner.setMinimum(min);

        return spinner;
    }

    public DateEntry createDateInput(Composite area, String title) {
        return newDateEntry(createField(area, title));
    }

    /** For a program with a calendar of its own. */
    protected DateEntry newDateEntry(Composite parent) {
        return new DateEntry(parent);
    }

    public FontInput createFontInput(Composite area, String title) {
        Composite row = createContainer(area, "row chooser");
        FontInput input = new FontInput(createTextInput(row, title, SWT.READ_ONLY));
        createChooseButton(row, () -> {
            FontDialog dialog = new FontDialog(getShell());
            if (input.getFont() != null) {
                dialog.setFontList(new FontData[]{input.getFont()});
            }
            FontData font = dialog.open();
            if (font != null) {
                input.setFont(font);
            }
        });

        return input;
    }

    public PrinterInput createPrinterInput(Composite area, String title) {
        Composite row = createContainer(area, "row chooser");
        Text name = createTextInput(row, title, SWT.READ_ONLY);
        PrinterInput input = new PrinterInput(name);
        createChooseButton(row, () -> {
            PrinterData data = new PrintDialog(getShell(), SWT.NONE).open();
            if (data != null && data.printToFile) {
                reject(name, text("no-print-to-file"));
            } else if (data != null) {
                input.setDriver(data.driver);
                input.setName(data.name);
            }
        });

        return input;
    }

    public ColorInput createColorInput(Composite area, String title, RGB rgb) {
        Composite row = createContainer(area, "row chooser");
        Canvas sample = new Canvas(createField(row, title), SWT.NONE);
        ColorInput input = new ColorInput(sample, rgb);
        createChooseButton(row, () -> {
            ColorDialog dialog = new ColorDialog(getShell());
            dialog.setRGB(input.getRgb());
            RGB chosen = dialog.open();
            if (chosen != null) {
                input.setRgb(chosen);
            }
        });

        return input;
    }

    /**
     * The colours of a button, shown on a button. It opens {@link SquareButtonColorsDialog}.
     *
     * @param colors the fill above and below, the border, the font
     */
    public MultiColorsSquareButtonInput createMultiColorsSquareButtonInput(Composite area, String title, String buttonText,
                                                                           RGB... colors) {
        SquareButton button = new SquareButton(createFrameless(area, title), SWT.PUSH);
        WidgetElement.setCSSClass(button, "colors-sample");
        button.setText(buttonText);
        MultiColorsSquareButtonInput input = new MultiColorsSquareButtonInput(button, colors);
        afterStyles.add(input::showColors); // or the sheet would win
        button.addSelectionListener(SelectionAdapterFactory.create(e -> {
            SquareButtonColorsDialog dialog = new SquareButtonColorsDialog(getShell(), input.getRgbs());
            if (dialog.open() == Window.OK) {
                input.setRgbs(dialog.getColors());
            }
        }));

        return input;
    }

    /** An input of the program's own in the frame of a field: make exactly one control inside. */
    public Field createField(Composite area, String title) {
        return place(new Field(area, title));
    }

    private Field createFrameless(Composite area, String title) {
        Field field = createField(area, title);
        WidgetElement.setCSSClass(field, "frameless");

        return field;
    }

    /** Whatever is made inside with the methods of the dialog stands in one line, in equal parts. */
    public Composite createRow(Composite area) {
        return createContainer(area, "row");
    }

    /** Whatever is made inside with the methods of the dialog stands one under another. */
    public Composite createColumn(Composite area) {
        return createContainer(area, "column");
    }

    /** Over a group of inputs. */
    public Label createHeading(Composite area, String text) {
        return createLabel(area, "heading", text);
    }

    /** A paragraph. */
    public Label createText(Composite area, String text) {
        return createLabel(area, "", text);
    }

    private Label createLabel(Composite area, String cssClass, String text) {
        Label label = new Label(area, SWT.WRAP);
        WidgetElement.setCSSClass(label, cssClass);
        label.setText(text.replace("&", "&&"));

        return place(label);
    }

    protected Composite createContainer(Composite area, String cssClass) {
        Composite container = new Composite(area, SWT.NONE);
        WidgetElement.setCSSClass(container, cssClass);
        container.setLayout(new GridLayout(1, true));

        return place(container);
    }

    private void createChooseButton(Composite row, Runnable choose) {
        SquareButton button = place(new SquareButton(row, SWT.PUSH));
        WidgetElement.setCSSClass(button, "on-card");
        button.setText(text("choose"));
        button.addSelectionListener(SelectionAdapterFactory.create(e -> choose.run()));
        ((GridLayout) row.getLayout()).makeColumnsEqualWidth = false;
        button.setLayoutData(new GridData(SWT.END, SWT.END, false, false));
    }

    /** The next place of the container. One with a layout of the program's own is left to the program. */
    protected <C extends Control> C place(C control) {
        Composite parent = control.getParent();
        if (parent.getLayout() instanceof GridLayout) {
            if (String.valueOf(WidgetElement.getCSSClass(parent)).startsWith("row")) {
                ((GridLayout) parent.getLayout()).numColumns = parent.getChildren().length;
            }
            control.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
        }

        return control;
    }

    @Override
    protected void configureShell(Shell newShell) {
        super.configureShell(newShell);
        newShell.setText(resolveTitle());
        WidgetElement.setCSSClass(newShell, "dialog");
        // without a title bar and a default button nobody else handles these keys
        newShell.addListener(SWT.Traverse, e -> {
            if (e.detail == SWT.TRAVERSE_ESCAPE) {
                e.detail = SWT.TRAVERSE_NONE;
                e.doit = false;
                escapePressed();
            } else if (e.detail == SWT.TRAVERSE_RETURN && e.doit && !(e.display.getFocusControl() instanceof SquareButton)) {
                e.detail = SWT.TRAVERSE_NONE;
                e.doit = false;
                enterPressed();
            }
        });
        WindowShadow.add(newShell);
    }

    @Override
    protected void setShellStyle(int newShellStyle) {
        super.setShellStyle(newShellStyle | SWT.NO_TRIM);
    }

    /** Anywhere in the dialog. */
    protected void escapePressed() {
        cancelPressed();
    }

    /** Anywhere but on a button, that one is pressed itself, and in a text of many lines. */
    protected void enterPressed() {
        SquareButton ok = getFooterButton(IDialogConstants.OK_ID);
        if (ok != null && ok.isEnabled()) {
            buttonPressed(IDialogConstants.OK_ID);
        }
    }

    @Override
    protected Control createDialogArea(Composite parent) {
        scroll = new ScrolledComposite(parent, SWT.V_SCROLL);
        scroll.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        scroll.setExpandHorizontal(true);
        scroll.setExpandVertical(true);
        area = new Composite(scroll, SWT.NONE);
        area.setLayout(new GridLayout());
        WidgetElement.setCSSClass(area, "dialog-area");
        scroll.setContent(area);
        scroll.addListener(SWT.Resize, e -> scroll.setMinHeight(area.computeSize(scroll.getClientArea().width, SWT.DEFAULT).y));

        title = createLabel(createContainer(area, "header"), "title", resolveTitle());
        createInputs(area);
        fillFields();

        return scroll;
    }

    @Override
    protected Control createButtonBar(Composite parent) {
        Composite footer = new Composite(parent, SWT.NONE);
        WidgetElement.setCSSClass(footer, "footer");
        footer.setLayoutData(new GridData(SWT.FILL, SWT.BOTTOM, true, false));
        createFooterButtons(footer);
        footer.setLayout(new GridLayout(Math.max(1, footer.getChildren().length), true));

        return footer;
    }

    protected SquareButton createFooterButton(Composite footer, int id, String label, boolean primary) {
        SquareButton button = new SquareButton(footer, SWT.PUSH);
        WidgetElement.setCSSClass(button, primary ? "primary" : "secondary");
        button.setText(label);
        button.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        button.addSelectionListener(SelectionAdapterFactory.create(e -> buttonPressed(id)));
        barButtons.put(id, button);

        return button;
    }

    /** By its id, or null. The buttons are not those of JFace, its getButton() knows nothing of them. */
    protected SquareButton getFooterButton(int id) {
        return barButtons.get(id);
    }

    @Override
    protected Control createContents(Composite parent) {
        Control contents = super.createContents(parent);
        applyStyles(getShell());
        afterStyles.forEach(Runnable::run);

        return contents;
    }

    /** On a touch screen a frame around a button is noise: none has the focus until Tab. An input keeps it. */
    @Override
    public void create() {
        super.create();
        if (!startsWithInput(area)) {
            area.forceFocus();
        }
        followKeyboard();
    }

    /** Whether the first thing that takes the focus is not a button. */
    private boolean startsWithInput(Composite parent) {
        for (Control child : parent.getChildren()) {
            if (child instanceof Composite && ((Composite) child).getChildren().length > 0) {
                if (startsWithInput((Composite) child)) {
                    return true;
                }
            } else if (child.isEnabled() && !(child instanceof Label)) {
                return !(child instanceof SquareButton) || child instanceof CheckBox;
            }
        }

        return false;
    }

    private void followKeyboard() {
        TouchKeyboardArea pane = new TouchKeyboardArea();
        Shell shell = getShell();
        shell.addListener(SWT.Dispose, e -> pane.dispose());
        if (pane.isKnown()) {
            shell.getDisplay().timerExec(KEYBOARD_CHECK_MS, new Runnable() {
                @Override
                public void run() {
                    if (!shell.isDisposed()) {
                        makeWayFor(pane.get());
                        shell.getDisplay().timerExec(KEYBOARD_CHECK_MS, this);
                    }
                }
            });
        }
    }

    /** Stands above the keyboard, and comes back when it is gone. */
    void makeWayFor(Rectangle keyboard) {
        if (keyboard.equals(this.keyboard)) {
            return;
        }
        this.keyboard = keyboard;
        Point size = getInitialSize();
        Point location = getInitialLocation(size);
        getShell().setBounds(location.x, location.y, size.x, size.y);
        getShell().layout(true, true);
        Field field = Field.of(getShell().getDisplay().getFocusControl());
        if (field != null && field.getShell() == getShell()) {
            scroll.showControl(field);
        }
    }

    @Override
    protected Point getInitialSize() {
        Rectangle screen = getScreen();
        int aside = 2 * Styles.pixels("margin");
        int width = Math.min(getWidth(), screen.width - aside);

        return new Point(width, Math.min(getShell().computeSize(width, SWT.DEFAULT, true).y, screen.height - aside));
    }

    /** In the middle of the window it belongs to. */
    @Override
    protected Point getInitialLocation(Point initialSize) {
        Rectangle behind = getParentShell() == null ? getScreen() : getParentShell().getBounds();

        int y = behind.y + (behind.height - initialSize.y) / 2;
        if (!keyboard.isEmpty()) {
            Rectangle screen = getScreen();
            y = Math.max(screen.y, Math.min(y, screen.y + screen.height - Styles.pixels("margin") - initialSize.y));
        }

        return new Point(behind.x + (behind.width - initialSize.x) / 2, y);
    }

    /** For content that has grown. */
    protected void fitHeight() {
        Point size = getInitialSize();
        if (size.y > getShell().getSize().y) {
            Point location = getInitialLocation(size);
            getShell().setBounds(location.x, location.y, size.x, size.y);
        }
        getShell().layout(true, true);
        scroll.setMinHeight(area.computeSize(scroll.getClientArea().width, SWT.DEFAULT).y);
    }

    /** What is seen of it: a keyboard at the lower edge covers the rest. */
    private Rectangle getScreen() {
        Rectangle screen = (getParentShell() == null ? getShell() : getParentShell()).getMonitor().getClientArea();
        if (screen.intersects(keyboard) && keyboard.y > screen.y && keyboard.y + keyboard.height >= screen.y + screen.height) {
            screen.height = keyboard.y - screen.y;
        }

        return screen;
    }

    @Override
    protected void okPressed() {
        String message = validate();
        if (message == null) {
            fillOutputObject();
            super.okPressed();
        } else if (!message.equals(REJECTED)) {
            log.debug("{}: {}", getClass().getSimpleName(), message);
            new MessageDialog(getShell(), SWT.ICON_ERROR | SWT.OK, message).open();
        }
    }

    @Override
    public int open() {
        Toasts.clear(); // dimmed ones look forgotten
        Shell parent = getParentShell();
        DarkPanel darkPanel = parent == null || !parent.isVisible() ? null : DarkPanel.of(parent);
        if (darkPanel != null) {
            darkPanel.show();
        }
        try {
            return super.open();
        } finally {
            if (darkPanel != null) {
                darkPanel.hide();
            }
        }
    }

    public static class PrinterInput {
        private final Text text;
        @Getter
        @Setter
        private String driver;
        @Getter
        private String name;

        public PrinterInput(Text text) {
            this.text = text;
        }

        public void setName(String name) {
            this.name = name;
            text.setText(name == null ? "" : name);
        }
    }

    public static class FontInput {
        private final Text text;
        @Getter
        private FontData font;

        public FontInput(Text text) {
            this.text = text;
        }

        public void setFont(FontData font) {
            this.font = font;
            text.setText(font == null ? "" : font.getName() + ", " + font.getHeight());
        }
    }

    public static class ColorInput {
        private final Control sample;
        @Getter
        private RGB rgb;

        public ColorInput(Control sample, RGB rgb) {
            this.sample = sample;
            sample.addListener(SWT.Paint, e -> {
                Color color = new Color(e.display, getRgb());
                e.gc.setBackground(color);
                e.gc.fillRectangle(((Canvas) sample).getClientArea());
                color.dispose();
            });
            setRgb(rgb);
        }

        public void setRgb(RGB rgb) {
            this.rgb = rgb;
            sample.redraw();
        }
    }
    public static class MultiColorsSquareButtonInput {
        private final SquareButton button;
        @Getter
        private RGB[] rgbs;

        public MultiColorsSquareButtonInput(SquareButton button, RGB... rgbs) {
            this.button = button;
            this.rgbs = rgbs.clone();
        }

        public void setRgbs(RGB... rgbs) {
            this.rgbs = rgbs.clone();
            showColors();
        }

        private void showColors() {
            button.setDefaultColors(Styles.color(rgbs[0]), Styles.color(rgbs[1]), Styles.color(rgbs[2]), Styles.color(rgbs[3]));
            button.refreshColors();
        }
    }
}
