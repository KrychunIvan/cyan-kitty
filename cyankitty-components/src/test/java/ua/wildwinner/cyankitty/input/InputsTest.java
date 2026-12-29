package ua.wildwinner.cyankitty.input;

import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.support.LabelProviderAdapter;
import ua.wildwinner.cyankitty.support.ModelComparator;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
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

    /** On a small terminal eight rows fit neither below the field nor above it. */
    @Test
    void theListStaysOnTheScreen() {
        Theme before = Styles.getTheme();
        Rectangle screen = display.getPrimaryMonitor().getClientArea();
        Styles.use(Theme.builder(display).screen(1280, 800).finger(screen.height / 9).build());
        try {
            shell.setVisible(false);
            shell.setBounds(screen.x + 100, screen.y, 600, screen.height);
            for (int part = 1; part < 9; part++) {
                DropDownViewer<Integer> viewer = new DropDownViewer<>(new Field(shell, null));
                viewer.setContentProvider(ArrayContentProvider.getInstance());
                viewer.setInput(new Integer[]{1, 2, 3, 4, 5, 6, 7, 8, 9});
                Field field = Field.of(viewer.getDropDown());
                Styles.apply(shell);
                Shell list = viewer.getTable().getShell();
                field.setBounds(10, screen.height * part / 10, 300, Styles.pixels("field"));
                Rectangle frame = display.map(field, null, field.getFrame());
                List<Rectangle> places = new ArrayList<>();
                Listener moved = e -> places.add(list.getBounds());
                list.addListener(SWT.Move, moved);
                tap(viewer.getDropDown());
                list.removeListener(SWT.Move, moved);
                Rectangle place = places.get(0);
                assertEquals(place, place.intersection(screen), "out of the screen at " + part);
                assertFalse(place.intersects(frame), "over its field at " + part);
                assertTrue(place.height >= 3 * viewer.getTable().getItemHeight(), "too low at " + part);
                field.dispose();
            }
        } finally {
            Styles.use(before);
        }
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
        SquareButton less = (SquareButton) spinner.getChildren()[2];
        Text text = (Text) spinner.getChildren()[0];
        SquareButton more = (SquareButton) spinner.getChildren()[4];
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
    void everyQuickTapOnAStepCounts() {
        NumberSpinner spinner = new NumberSpinner(shell);
        SquareButton more = (SquareButton) spinner.getChildren()[4];
        more.setSize(47, 47);
        for (int tap = 1; tap <= 4; tap++) {
            for (int type : new int[]{SWT.MouseDown, SWT.MouseUp}) {
                Event event = new Event();
                event.button = 1;
                event.count = tap;
                event.x = event.y = 20;
                more.notifyListeners(type, event);
            }
        }
        assertEquals(4, spinner.getSelection());
    }

    /** The signs stand on the input itself, side by side: a finger does not go across the form from one to the other. */
    @Test
    void theStepsOfASpinnerAreFlatAndAlike() {
        Field field = new Field(shell, null);
        NumberSpinner spinner = new NumberSpinner(field);
        spinner.setMinimum(0);
        Styles.apply(shell);
        field.setSize(300, Styles.pixels("field"));
        field.layout(true, true);
        SquareButton less = (SquareButton) spinner.getChildren()[2];
        SquareButton more = (SquareButton) spinner.getChildren()[4];
        assertFalse(less.isEnabled());
        assertEquals(Styles.color("color.card"), less.getCurrentColors()[0]);
        assertEquals(Styles.color("color.card"), more.getCurrentColors()[0]);
        assertEquals(less.getSize(), more.getSize());
        assertEquals(new RGB(255, 255, 255), pixel(less, 0, less.getSize().y / 2), "a border");
        assertEquals(more.getLocation().x, less.getLocation().x + less.getSize().x + 1, "only a line between them");
        assertEquals(spinner.getSize().x, more.getLocation().x + more.getSize().x);
        Control line = spinner.getChildren()[3];
        assertEquals(Styles.color("color.border-subtle").getRGB(), line.getBackground().getRGB());
        assertEquals(more.getSize().y, line.getSize().y);
        less.setEnabled(true);
        assertInTheMiddle(less);
        assertInTheMiddle(more);
    }

    @Test
    void aDisabledBoxIsSeen() {
        CheckBox box = new CheckBox(shell, "Excise stamp");
        Styles.apply(shell);
        box.setEnabled(false);
        box.setSize(box.computeSize(SWT.DEFAULT, SWT.DEFAULT));
        assertEquals(Styles.color("color.disabled-border").getRGB(), pixel(box, box.getInnerMarginWidth() + Styles.pixels("check-box") / 2,
                (box.getSize().y - Styles.pixels("check-box")) / 2));
    }

    /** The sign of a font stands on the line of its text, lower than the middle. */
    private void assertInTheMiddle(SquareButton button) {
        Point size = button.getSize();
        ImageData painted = paint(button);
        Rectangle sign = null;
        for (int x = 0; x < size.x; x++) {
            for (int y = 0; y < size.y; y++) {
                if (painted.palette.getRGB(painted.getPixel(x, y)).red < 128) {
                    Rectangle dot = new Rectangle(x, y, 1, 1);
                    sign = sign == null ? dot : sign.union(dot);
                }
            }
        }
        assertNotNull(sign, "no sign");
        assertEquals(size.x / 2.0, sign.x + sign.width / 2.0, 0.5, button.getText());
        assertEquals(size.y / 2.0, sign.y + sign.height / 2.0, 0.5, button.getText());
    }

    private RGB pixel(Control control, int x, int y) {
        ImageData data = paint(control);

        return data.palette.getRGB(data.getPixel(x, y));
    }

    private ImageData paint(Control control) {
        Point size = control.getSize();
        Image image = new Image(display, size.x, size.y);
        Event event = new Event();
        event.gc = new GC(image);
        event.gc.setFont(control.getFont());
        control.notifyListeners(SWT.Paint, event);
        ImageData data = image.getImageData();
        event.gc.dispose();
        image.dispose();

        return data;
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
