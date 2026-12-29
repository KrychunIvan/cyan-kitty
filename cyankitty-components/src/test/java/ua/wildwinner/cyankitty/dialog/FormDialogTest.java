package ua.wildwinner.cyankitty.dialog;

import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.window.Window;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.input.*;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.support.LabelProviderAdapter;
import ua.wildwinner.cyankitty.support.TouchKeyboardArea;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

class FormDialogTest {

    private static class DishDialog extends FormDialog {
        Text code;
        Text price;
        Text note;
        DropDownViewer<String> group;
        CheckBox byWeight;
        NumberSpinner copies;
        String saved;

        DishDialog(Shell parent) {
            super(parent);
            setTitle("Fish & chips");
        }

        @Override
        protected void createInputs(Composite area) {
            Composite row = createRow(area);
            code = createTextInput(row, "Code");
            price = createTextInput(row, "Price", SWT.RIGHT);
            group = createComboViewer(area, "Group", new String[]{"Soups", "Fish"}, new LabelProviderAdapter<>(), null);
            copies = createSpinnerInput(area, "Copies", 1, 3);
            byWeight = createCheckButtonInput(area, "By weight");
            note = createMultilineTextInput(area, "Note", 3);
        }

        @Override
        protected void fillFields() {
            price.setText("130,0o");
            group.setValue("Fish");
        }

        @Override
        protected String validate() {
            return price.getText().matches("[\\d.]+") ? null : reject(price, "The price is a number, like 130.00");
        }

        @Override
        protected void fillOutputObject() {
            saved = price.getText();
        }
    }

    private static Display display;
    private Shell shell;

    @BeforeAll
    static void openDisplay() {
        display = new Display();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(48).build());
        // nothing is shown on the desktop
        display.addFilter(SWT.Show, e -> {
            if (e.widget instanceof Shell) {
                ((Shell) e.widget).setLocation(-20_000, -20_000);
            }
        });
    }

    @AfterAll
    static void closeDisplay() {
        display.dispose();
    }

    @BeforeEach
    void open() {
        shell = new Shell(display);
        shell.setBounds(-20_000, -20_000, 1000, 700);
        shell.setVisible(true);
    }

    @AfterEach
    void close() {
        shell.dispose();
    }

    private <D extends FormDialog> D show(D dialog) {
        dialog.setBlockOnOpen(false);
        dialog.create();
        dialog.getShell().setVisible(true);
        settle();

        return dialog;
    }

    private void settle() {
        while (display.readAndDispatch()) {
            assertFalse(shell.isDisposed());
        }
    }

    private void waitFor(BooleanSupplier condition) {
        long end = System.currentTimeMillis() + 5000;
        while (!condition.getAsBoolean() && System.currentTimeMillis() < end) {
            if (!display.readAndDispatch()) {
                LockSupport.parkNanos(5_000_000);
            }
        }
        assertTrue(condition.getAsBoolean());
    }

    private boolean traverse(Control control, int detail) {
        Event event = new Event();
        event.detail = detail;
        event.doit = true;
        control.notifyListeners(SWT.Traverse, event);

        return event.doit;
    }

    private RGB color(String name) {
        return Styles.color("color." + name).getRGB();
    }

    private Rectangle inShell(Control control) {
        Rectangle bounds = control.getBounds();
        Point origin = control.getShell().toControl(control.getParent().toDisplay(bounds.x, bounds.y));

        return new Rectangle(origin.x, origin.y, bounds.width, bounds.height);
    }

    @Test
    void inputsStandOneUnderAnotherAndARowInOneLine() {
        DishDialog dialog = show(new DishDialog(shell));
        Rectangle code = inShell(Field.of(dialog.code));
        Rectangle price = inShell(Field.of(dialog.price));
        Rectangle group = inShell(Field.of(dialog.group.getDropDown()));
        assertEquals(code.y, price.y);
        assertEquals(code.width, price.width, 1);
        assertEquals(price.x, code.x + code.width + Styles.pixels("dialog-row-gap"));
        assertEquals(group.y, code.y + code.height + Styles.pixels("dialog-row-gap"));
        assertEquals(price.x + price.width, group.x + group.width, 1);
        assertEquals(Styles.pixels("dialog-side"), group.x);
        assertEquals(Styles.pixels("dialog-width"), dialog.getShell().getSize().x);
        Field name = Field.of(dialog.group.getDropDown());
        assertEquals(name.getSize().x * 30 / 100, name.getFrame().x, "the caption is on the left of a lone input");
        assertEquals(0, Field.of(dialog.code).getFrame().x, "and above one in a row");
        assertEquals(name.getFrame().x, dialog.byWeight.getLocation().x, "a check box stands under the inputs");
        dialog.close();
    }

    @Test
    void aCheckBoxInARowIsLevelWithTheInputs() {
        CheckBox[] boxes = new CheckBox[2];
        Text[] text = new Text[1];
        FormDialog dialog = show(new FormDialog(shell) {
            @Override
            protected void createInputs(Composite area) {
                setTitle("Row");
                Composite row = createRow(area);
                text[0] = createTextInput(row, "Code");
                boxes[0] = createCheckButtonInput(row, "By weight");
                boxes[1] = createCheckButtonInput(createColumn(createRow(area)), "Alone");
            }
        });
        Field code = Field.of(text[0]);
        assertEquals(inShell(code).y + code.getFrame().y, inShell(boxes[0]).y);
        assertEquals(Field.of(boxes[1]).getSize().y, boxes[1].getSize().y, "no place for a caption it has not got");
        dialog.close();
    }

    @Test
    void sizesAndColoursComeFromTheSheet() {
        DishDialog dialog = show(new DishDialog(shell));
        assertEquals(Styles.pixels("field"), Field.of(dialog.code).getFrame().height);
        assertTrue(Field.of(dialog.note).getFrame().height >= 3 * dialog.note.getLineHeight());
        SquareButton ok = dialog.getFooterButton(IDialogConstants.OK_ID);
        SquareButton cancel = dialog.getFooterButton(IDialogConstants.CANCEL_ID);
        assertEquals(color("accent"), ok.getBackground().getRGB());
        assertEquals(color("card"), cancel.getBackground().getRGB());
        assertEquals(color("dialog-bar"), ok.getParent().getBackground().getRGB());
        assertEquals(color("card"), dialog.area.getBackground().getRGB());
        assertTrue(cancel.getLocation().x < ok.getLocation().x, "the main button is on the right");
        assertEquals(cancel.getSize().x, ok.getSize().x, 1);
        assertEquals(Styles.pixels("button"), ok.getSize().y);
        assertEquals("Fish && chips", dialog.title.getText());
        dialog.close();
    }

    @Test
    void anErrorStandsUnderItsFieldAndTheDialogStays() {
        DishDialog dialog = show(new DishDialog(shell));
        int height = dialog.getShell().getSize().y;
        dialog.okPressed();
        settle();
        Field price = Field.of(dialog.price);
        assertNull(dialog.saved);
        assertEquals(Field.INVALID, price.getState());
        assertEquals("The price is a number, like 130.00", price.getError());
        assertTrue(dialog.getShell().getSize().y > height, "the dialog makes room for the message");
        Rectangle group = inShell(Field.of(dialog.group.getDropDown()));
        dialog.price.setText("130.00");
        settle();
        assertNull(price.getError(), "correcting it takes the message away");
        assertEquals(group, inShell(Field.of(dialog.group.getDropDown())), "and nothing jumps");
        dialog.okPressed();
        assertEquals("130.00", dialog.saved);
        assertNull(dialog.getShell());
        assertEquals(Window.OK, dialog.getReturnCode());
    }

    @Test
    void anInvalidFieldIsRed() {
        DishDialog dialog = show(new DishDialog(shell));
        Field price = Field.of(dialog.price);
        assertEquals(color("border"), pixel(price, 0));
        price.setError("No");
        settle();
        assertEquals(color("danger"), pixel(price, 0));
        assertEquals(color("danger"), pixel(price, 1), "and thicker");
        dialog.close();
    }

    private RGB pixel(Field field, int x) {
        Image image = new Image(display, field.getSize().x, field.getSize().y);
        Event event = new Event();
        event.gc = new GC(image);
        field.notifyListeners(SWT.Paint, event);
        event.gc.dispose();
        ImageData data = image.getImageData();
        image.dispose();
        Rectangle frame = field.getFrame();

        return data.palette.getRGB(data.getPixel(x, frame.y + frame.height / 2));
    }

    @Test
    void keysWorkWithoutATitleBar() {
        DishDialog dialog = show(new DishDialog(shell));
        assertFalse(traverse(dialog.getShell(), SWT.TRAVERSE_RETURN));
        assertNotNull(Field.of(dialog.price).getError(), "Enter is the main button");
        dialog.price.setText("1");
        dialog.getFooterButton(IDialogConstants.OK_ID).setEnabled(false);
        traverse(dialog.getShell(), SWT.TRAVERSE_RETURN);
        assertNotNull(dialog.getShell(), "a disabled button is not pressed by Enter");
        traverse(dialog.getShell(), SWT.TRAVERSE_ESCAPE);
        assertNull(dialog.getShell());
        assertEquals(Window.CANCEL, dialog.getReturnCode());
    }

    @Test
    void enterInALongTextIsANewLine() {
        DishDialog dialog = show(new DishDialog(shell));
        Event event = new Event();
        event.detail = SWT.TRAVERSE_RETURN;
        event.doit = false; // so a text of many lines keeps it to itself
        dialog.getShell().notifyListeners(SWT.Traverse, event);
        assertNull(Field.of(dialog.price).getError());
        dialog.close();
    }

    @Test
    void itMakesWayForTheTouchKeyboard() {
        DishDialog dialog = show(new DishDialog(shell));
        Rectangle screen = display.getPrimaryMonitor().getClientArea();
        shell.setBounds(screen);
        Rectangle before = place(dialog);
        for (int part = 7; part >= 3; part--) {
            int top = screen.y + screen.height * part / 10;
            dialog.makeWayFor(new Rectangle(screen.x, top, screen.width, screen.y + screen.height - top));
            Rectangle now = dialog.getShell().getBounds();
            assertTrue(now.y >= screen.y && now.y + now.height <= top, now + " under a keyboard at " + top);
            assertTrue(inShell(dialog.getFooterButton(IDialogConstants.OK_ID)).y < now.height, "the buttons stay");
        }
        dialog.makeWayFor(new Rectangle(screen.x + 50, screen.y + 100, 300, 200));
        assertEquals(before, dialog.getShell().getBounds(), "one that floats covers no edge");
        dialog.makeWayFor(new Rectangle(0, 0, 0, 0));
        assertEquals(before, dialog.getShell().getBounds(), "and it comes back");
        dialog.close();
    }

    private Rectangle place(FormDialog dialog) {
        Point size = dialog.getInitialSize();
        Point location = dialog.getInitialLocation(size);

        return new Rectangle(location.x, location.y, size.x, size.y);
    }

    /** Asks the system itself; nothing is opened. */
    @Test
    void windowsTellsWhereItsKeyboardIs() {
        TouchKeyboardArea area = new TouchKeyboardArea();
        assertTrue(area.isKnown());
        assertNotNull(area.get());
        area.dispose();
        assertTrue(area.get().isEmpty());
    }

    @Test
    void aFormTallerThanTheScreenIsScrolled() {
        FormDialog dialog = show(new FormDialog(shell) {
            @Override
            protected void createInputs(Composite area) {
                setTitle("Long");
                for (int i = 0; i < 40; i++) {
                    createTextInput(area, "Input " + i);
                }
            }
        });
        assertTrue(dialog.getShell().getSize().y <= shell.getMonitor().getClientArea().height);
        assertTrue(dialog.area.getSize().y > dialog.getShell().getSize().y);
        assertTrue(inShell(dialog.getFooterButton(IDialogConstants.OK_ID)).y < dialog.getShell().getSize().y, "the buttons stay");
        dialog.close();
    }

    @Test
    void whatIsBehindIsDimmedAndComesBack() {
        AtomicInteger shades = new AtomicInteger();
        FormDialog dialog = new DishDialog(shell);
        display.asyncExec(() -> {
            FormDialog second = new DishDialog(shell);
            display.asyncExec(() -> {
                shades.set((int) Arrays.stream(shell.getShells()).filter(s -> s.getAlpha() == Styles.pixels("shade-alpha")).count());
                second.close();
                display.asyncExec(dialog::close);
            });
            second.open();
        });
        dialog.open();
        assertEquals(2, shades.get());
        assertEquals(0, shell.getShells().length);
    }

    @Test
    void aQuestionAnswersWithTheCodesOfSwt() {
        MessageDialog yes = message(SWT.YES | SWT.NO | SWT.ICON_QUESTION);
        traverse(yes.getShell(), SWT.TRAVERSE_ESCAPE);
        assertEquals(SWT.NO, yes.getResultCode(), "Esc never agrees");
        MessageDialog cancel = message(SWT.OK | SWT.CANCEL);
        assertEquals(SWT.CANCEL, cancel.getResultCode());
        cancel.enterPressed();
        assertEquals(SWT.OK, cancel.getResultCode());
        MessageDialog plain = message(SWT.ICON_ERROR);
        assertEquals(color("dialog-danger"), plain.title.getForeground().getRGB());
        assertNotNull(((Label) plain.title.getParent().getChildren()[0]).getImage(), "a failure is unmistakable");
        assertEquals(color("accent"), button(plain, 0).getBackground().getRGB(), "red is for what cannot be undone");
        button(plain, 0).notifyListeners(SWT.Selection, new Event());
        assertNull(plain.getShell());
        assertEquals(SWT.OK, plain.getResultCode());
    }

    private MessageDialog message(int style) {
        return show(new MessageDialog(shell, style, "The receipt is not printed"));
    }

    private SquareButton button(FormDialog dialog, int index) {
        return (SquareButton) ((Composite) dialog.buttonBar).getChildren()[index];
    }

    @Test
    void theMainButtonIsTheLastAndRedWhenIrreversible() {
        MessageDialog dialog = new MessageDialog(shell, SWT.YES | SWT.NO | SWT.CANCEL, "Delete?");
        dialog.setIrreversible(true);
        show(dialog);
        assertEquals(color("card"), button(dialog, 0).getBackground().getRGB());
        assertEquals(color("danger"), button(dialog, 2).getBackground().getRGB());
        button(dialog, 2).notifyListeners(SWT.Selection, new Event());
        assertEquals(SWT.YES, dialog.getResultCode());
    }

    /** A finger needs no focus, and a scanner ends its code with Enter. */
    @Test
    void enterDoesNotAgreeToWhatCannotBeUndone() {
        MessageDialog dialog = new MessageDialog(shell, SWT.YES | SWT.CANCEL, "Delete?");
        dialog.setIrreversible(true);
        show(dialog);
        traverse(dialog.getShell(), SWT.TRAVERSE_RETURN);
        assertNotNull(dialog.getShell(), "deleted by Enter");
        dialog.close();
    }

    @Test
    void noButtonHasTheFocusUntilTab() {
        for (FormDialog dialog : Arrays.asList(new MessageDialog(shell, SWT.YES | SWT.NO, "Print?"),
                new CountdownDialog(shell, 60, null), new DishDialog(shell))) {
            dialog.setBlockOnOpen(false);
            dialog.open();
            settle();
            Control focus = display.getFocusControl();
            assertNotNull(focus, dialog.getClass().getName());
            assertSame(dialog.getShell(), focus.getShell());
            assertFalse(focus instanceof SquareButton, dialog.getClass().getName());
            assertEquals(dialog instanceof DishDialog, focus instanceof Text, "a form starts from its first input");
            if (!(dialog instanceof DishDialog)) {
                focus.traverse(SWT.TRAVERSE_TAB_NEXT);
                assertTrue(display.getFocusControl() instanceof SquareButton, "Tab goes to the buttons");
            }
            dialog.close();
        }
    }

    @Test
    void aLongMessageIsWrappedNotCut() {
        MessageDialog dialog = message(SWT.OK);
        int height = dialog.getShell().getSize().y;
        dialog.close();
        MessageDialog tall = show(new MessageDialog(shell, SWT.OK, String.join(" ", Collections.nCopies(80, "word"))));
        assertTrue(tall.getShell().getSize().y > height + 2 * Styles.pixels("text-body"));
        assertEquals(Styles.pixels("message-width"), tall.getShell().getSize().x);
        tall.close();
    }

    @Test
    void aDelayedButtonWaits() {
        MessageDialog dialog = new MessageDialog(shell, SWT.OK | SWT.CANCEL, "Read this");
        dialog.delayedConfirm(1);
        show(dialog);
        assertTrue(button(dialog, 0).isEnabled());
        assertFalse(button(dialog, 1).isEnabled());
        dialog.enterPressed();
        assertNotNull(dialog.getShell());
        waitFor(() -> button(dialog, 1).isEnabled());
        dialog.enterPressed();
        assertEquals(SWT.OK, dialog.getResultCode());
    }

    @Test
    void numbersAreChecked() {
        DoubleInputDialog dialog = new DoubleInputDialog(shell, "Weight", "Kilograms");
        dialog.setMin(0.1);
        dialog.setMax(20.0);
        show(dialog);
        dialog.okPressed();
        assertNotNull(Field.of(dialog.input).getError(), "empty");
        dialog.input.setText("x");
        assertEquals("", dialog.input.getText());
        dialog.input.setText("30");
        dialog.okPressed();
        assertNotNull(Field.of(dialog.input).getError(), "over the limit");
        dialog.input.setText("1,5");
        dialog.okPressed();
        assertEquals(1.5, dialog.getResult());
    }

    @Test
    void aTextIsAcceptedByItsPattern() {
        TextInputDialog dialog = new TextInputDialog(shell, "Phone", "Number", "\\d{3}");
        dialog.setValue("12");
        show(dialog);
        SquareButton ok = dialog.getFooterButton(IDialogConstants.OK_ID);
        assertTrue(ok.isEnabled(), "a dead button does not say what is wrong");
        dialog.okPressed();
        assertNotNull(Field.of(focusable(dialog.area)).getError());
        ((Text) Field.of(focusable(dialog.area)).getInput()).setText(" 123 ");
        dialog.okPressed();
        assertEquals("123", dialog.getValue());
    }

    private Control focusable(Composite area) {
        return ((Field) area.getChildren()[1]).getInput();
    }

    @Test
    void operationsAreOfOneWidth() {
        ModalFrame dialog = new ModalFrame(shell, "More");
        for (String name : new String[]{"X", "Merge the bills", "Move"}) {
            dialog.addControl(parent -> new SquareButton(parent, SWT.PUSH).setText(name));
        }
        show(dialog);
        Control[] buttons = ((Composite) dialog.area.getChildren()[1]).getChildren();
        assertEquals(buttons[0].getSize(), buttons[1].getSize());
        assertTrue(buttons[0].getSize().y >= Styles.pixels("button"));
        dialog.close();
    }

    @Test
    void aRangeOfDatesIsChecked() {
        DateRangeInputDialog dialog = show(new DateRangeInputDialog(shell, "Report"));
        assertEquals(LocalDate.now().withDayOfMonth(1), dialog.getFrom());
        Control[] fields = ((Composite) dialog.area.getChildren()[1]).getChildren();
        assertEquals(inShell(fields[0]).y, inShell(fields[1]).y, "in one line");
        DateEntry to = (DateEntry) ((Field) fields[1]).getInput();
        to.setDate(LocalDate.now().minusYears(1));
        dialog.okPressed();
        assertNotNull(((Field) fields[1]).getError());
        to.setDate(LocalDate.now().plusDays(1));
        dialog.okPressed();
        assertNull(dialog.getShell());
        assertEquals(LocalDate.now().plusDays(1), dialog.getTo());
    }

    @Test
    void aRangeOfNumbersIsChecked() {
        NumberRangeInputDialog dialog = new NumberRangeInputDialog(shell, "Receipts");
        dialog.setRange(20, 10);
        show(dialog);
        Control[] fields = ((Composite) dialog.area.getChildren()[1]).getChildren();
        dialog.okPressed();
        assertNotNull(((Field) fields[1]).getError());
        ((NumberSpinner) ((Field) fields[1]).getInput()).setSelection(20);
        dialog.okPressed();
        assertEquals(20, dialog.getFrom());
        assertEquals(20, dialog.getTo());
    }

    @Test
    void theColoursOfAButtonAreShownOnIt() {
        RGB red = new RGB(200, 0, 0);
        RGB white = new RGB(255, 255, 255);
        FormDialog.MultiColorsSquareButtonInput[] input = new FormDialog.MultiColorsSquareButtonInput[1];
        FormDialog dialog = show(new FormDialog(shell) {
            @Override
            protected void createInputs(Composite area) {
                setTitle("Colours");
                input[0] = createMultiColorsSquareButtonInput(area, "Dishes", "Sample", red, red, white, white);
            }
        });
        SquareButton sample = (SquareButton) focusable(dialog.area);
        assertEquals(red, sample.getCurrentColors()[0].getRGB(), "not those of the sheet");
        input[0].setRgbs(white, white, red, red);
        assertEquals(white, sample.getCurrentColors()[0].getRGB());
        assertEquals(red, sample.getCurrentColors()[3].getRGB());
        boolean[] opened = new boolean[1];
        display.asyncExec(() -> { // it starts from what was chosen last, not from the first colours
            for (Shell window : display.getShells()) {
                if (window.getData() instanceof SquareButtonColorsDialog) {
                    opened[0] = true;
                    ((SquareButtonColorsDialog) window.getData()).okPressed();
                }
            }
        });
        sample.notifyListeners(SWT.Selection, new Event());
        assertTrue(opened[0]);
        assertArrayEquals(new RGB[]{white, white, red, red}, input[0].getRgbs());
        dialog.close();
    }

    @Test
    void aStyledDialogHasWhiteCardsOnGrey() {
        Composite[] box = new Composite[1];
        Label[] label = new Label[1];
        FormDialog dialog = show(new StyledDialog(shell) {
            @Override
            protected void createInputs(Composite area) {
                setTitle("Preview");
                box[0] = createBox(area);
                label[0] = createText(box[0], "The receipt");
            }
        });
        assertEquals(color("dialog-bar"), dialog.area.getBackground().getRGB());
        assertEquals(color("card"), box[0].getBackground().getRGB());
        assertEquals(color("card"), label[0].getBackground().getRGB());
        assertEquals(Styles.pixels("dialog-row-gap"), label[0].getLocation().x);
        dialog.close();
    }

    @Test
    void everyLanguageHasEveryText() {
        ResourceBundle english = texts("en");
        for (String language : new String[]{"ru", "uk"}) {
            ResourceBundle texts = texts(language);
            for (String key : english.keySet()) {
                assertTrue(key.equals("ok") || !texts.getString(key).equals(english.getString(key)), language + " " + key);
            }
            String cancel = "\u00AB" + texts.getString("cancel") + "\u00BB";
            assertTrue(texts.getString("countdown-message").contains(cancel), "names the button as it is written on it");
        }
    }

    private ResourceBundle texts(String language) {
        return ResourceBundle.getBundle("ua.wildwinner.cyankitty.dialog.messages", new Locale(language));
    }

    @Test
    void theCountdownRunsUnlessCancelled() {
        AtomicInteger runs = new AtomicInteger();
        CountdownDialog dialog = show(new CountdownDialog(shell, 1, runs::incrementAndGet));
        waitFor(() -> runs.get() == 1);
        assertNull(dialog.getShell());
        CountdownDialog cancelled = show(new CountdownDialog(shell, 1, runs::incrementAndGet));
        traverse(cancelled.getShell(), SWT.TRAVERSE_ESCAPE);
        assertNull(cancelled.getShell());
        assertEquals(1, runs.get());
    }
}
