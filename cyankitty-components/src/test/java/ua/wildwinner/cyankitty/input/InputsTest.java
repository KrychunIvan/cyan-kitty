package ua.wildwinner.cyankitty.input;

import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.support.LabelProviderAdapter;
import ua.wildwinner.cyankitty.support.ModelComparator;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class InputsTest {

    private static Display display;
    private Shell shell;

    @BeforeAll
    static void openDisplay() {
        display = new Display();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(48).build());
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

    private void tap(Control control) {
        Event event = new Event();
        event.button = 1;
        event.count = 1;
        event.x = event.y = 2;
        control.notifyListeners(SWT.MouseDown, event);
        control.notifyListeners(SWT.MouseUp, event);
    }

    private AtomicInteger count(Control control) {
        AtomicInteger events = new AtomicInteger();
        control.addListener(SWT.Selection, e -> events.incrementAndGet());

        return events;
    }

    @Test
    void aCheckBoxTooNarrowForItsTextGrowsDown() {
        CheckBox box = new CheckBox(shell, "Through the cash register of the bar on the second floor");
        Point wide = box.computeSize(SWT.DEFAULT, SWT.DEFAULT);
        assertEquals(wide.y, box.computeSize(wide.x, SWT.DEFAULT).y, "one line when there is room");
        assertTrue(box.computeSize(wide.x / 4, SWT.DEFAULT).y > wide.y, "the text is cut");
    }

    @Test
    void aCheckBoxFlipsItself() {
        CheckBox box = new CheckBox(shell, "By weight");
        box.setSize(200, 48);
        AtomicInteger events = count(box);
        tap(box);
        assertTrue(box.getSelection());
        tap(box);
        assertFalse(box.getSelection());
        assertEquals(2, events.get());
        box.setEnabled(false);
        box.setSelection(true);
        assertTrue(box.getSelection(), "the program may set a disabled one");
        tap(box);
        assertTrue(box.getSelection(), "a finger may not");
        assertEquals(2, events.get());
    }

    @Test
    void aDropDownShowsAndChooses() {
        Field field = new Field(shell, "Zone");
        DropDownViewer<Integer> viewer = new DropDownViewer<>(field);
        DropDown dropDown = viewer.getDropDown();
        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setLabelProvider(LabelProviderAdapter.<Integer>create(n -> "No " + n));
        viewer.setComparator(new ModelComparator<>(Comparator.<Integer>reverseOrder()));
        viewer.setInput(new Integer[]{1, 2, 3});
        field.setSize(300, 80);
        Styles.apply(shell);
        AtomicInteger events = count(dropDown);
        AtomicInteger changes = new AtomicInteger();
        viewer.addSelectionChangedListener(e -> changes.incrementAndGet());
        assertEquals("", dropDown.getText());
        assertNull(viewer.getValue());
        viewer.setValue(2);
        assertEquals("No 2", dropDown.getText());
        assertEquals(0, events.get(), "only the user makes events");
        tap(dropDown);
        Table list = viewer.getTable();
        assertTrue(list.isVisible());
        assertEquals("No 3", list.getItem(0).getText());
        assertTrue(list.getItemHeight() >= Styles.pixels("row"), "a row is as high as a finger");
        list.setSelection(0);
        list.notifyListeners(SWT.Selection, new Event());
        list.notifyListeners(SWT.MouseUp, new Event());
        assertFalse(list.isVisible());
        assertEquals(3, viewer.getValue());
        assertEquals("No 3", dropDown.getText());
        assertEquals(1, events.get());
        assertEquals(2, changes.get());
        dropDown.setEnabled(false);
        tap(dropDown);
        assertFalse(list.isVisible());
    }

    @Test
    void theListGoesWithItsField() {
        DropDownViewer<String> viewer = new DropDownViewer<>(new Field(shell, null));
        Shell list = viewer.getTable().getShell();
        viewer.getDropDown().dispose();
        assertTrue(list.isDisposed());
    }

    @Test
    void aSpinnerKeepsToItsLimits() {
        NumberSpinner spinner = new NumberSpinner(shell);
        spinner.setMaximum(12);
        spinner.setMinimum(1);
        AtomicInteger events = count(spinner);
        assertEquals(1, spinner.getSelection());
        SquareButton less = (SquareButton) spinner.getChildren()[0];
        Text text = (Text) spinner.getChildren()[1];
        SquareButton more = (SquareButton) spinner.getChildren()[2];
        assertFalse(less.isEnabled());
        more.notifyListeners(SWT.Selection, new Event());
        assertEquals("2", text.getText());
        assertTrue(less.isEnabled());
        text.setText("5x");
        assertEquals("2", text.getText(), "only digits");
        text.setText("40");
        assertEquals(12, spinner.getSelection());
        text.notifyListeners(SWT.FocusOut, new Event());
        assertEquals("12", text.getText());
        assertFalse(more.isEnabled());
        assertEquals(2, events.get());
        text.setText("");
        assertEquals(12, spinner.getSelection(), "an empty one is still the last number");
        spinner.setEnabled(false);
        assertFalse(less.isEnabled());
    }

    @Test
    void oneOfAFewIsChosen() {
        RadioButtons<String> choice = new RadioButtons<>(shell, 3, Arrays.asList("Slow", "Spoilt", "Mistake", "Other"), new LabelProviderAdapter<>());
        Styles.apply(shell);
        AtomicInteger events = count(choice);
        assertNull(choice.getSelection());
        choice.setSelection("Slow");
        choice.getChildren()[1].notifyListeners(SWT.Selection, new Event());
        assertEquals("Spoilt", choice.getSelection());
        assertFalse(((SquareButton) choice.getChildren()[0]).getSelection());
        assertTrue(((SquareButton) choice.getChildren()[1]).getSelection());
        assertEquals(1, events.get());
    }

    @Test
    void aDateIsPicked() {
        DateEntry entry = new DateEntry(shell);
        entry.setSize(200, 40);
        entry.setDate(LocalDate.of(2026, 12, 5));
        assertEquals("05.12.2026", entry.getText());
        AtomicInteger events = count(entry);
        tap(entry);
        DateTime calendar = (DateTime) shell.getShells()[0].getChildren()[0];
        assertEquals(5, calendar.getDay());
        assertEquals(11, calendar.getMonth());
        calendar.setDate(2027, 0, 31);
        calendar.notifyListeners(SWT.Selection, new Event());
        assertEquals(LocalDate.of(2027, 1, 31), entry.getDate());
        assertEquals(1, events.get());
        entry.setDate(null);
        assertEquals("", entry.getText());
    }

    @Test
    void aTapOnTheFrameGoesToTheText() {
        Field field = new Field(shell, "Price");
        Text text = new Text(field, SWT.SINGLE);
        text.setText("130");
        Styles.apply(shell);
        field.setSize(300, 100);
        Rectangle frame = field.getFrame();
        Button other = new Button(shell, SWT.PUSH);
        shell.forceActive();
        other.setFocus();
        press(field, frame.x + 1, frame.y - 2);
        assertFalse(text.isFocusControl(), "beside the frame");
        press(field, frame.x + frame.width - 2, frame.y + 2);
        assertTrue(text.isFocusControl());
        assertEquals(new Point(3, 3), text.getSelection());
        press(field, frame.x + 1, frame.y + 2);
        assertEquals(new Point(0, 0), text.getSelection(), "before the text");
    }

    private void press(Control control, int x, int y) {
        Event event = new Event();
        event.button = 1;
        event.x = x;
        event.y = y;
        control.notifyListeners(SWT.MouseDown, event);
    }

    @Test
    void aFieldFindsItselfByItsInput() {
        Field field = new Field(shell, "Q&A");
        Text text = new Text(field, SWT.SINGLE);
        assertSame(field, Field.of(text));
        assertSame(text, field.getInput());
        assertNull(Field.of(new Text(shell, SWT.SINGLE)));
        assertEquals("Q&A", field.getTitle());
        field.setEnabled(false);
        assertFalse(text.isEnabled());
    }
}
