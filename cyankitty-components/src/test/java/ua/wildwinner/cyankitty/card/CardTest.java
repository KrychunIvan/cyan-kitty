package ua.wildwinner.cyankitty.card;

import lombok.Value;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.jface.viewers.ArrayContentProvider;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import ua.wildwinner.cyankitty.tiles.TilesViewer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class CardTest {

    @Value
    private static class Delivery {
        String number;
        List<String> lines;
        boolean late;
    }

    private static class DeliveryCard extends Card<Delivery> {
        final Label number;
        final Composite lines;
        final SquareButton call;
        int renders;
        int stylings;

        DeliveryCard(Composite parent, Delivery delivery) {
            super(parent);
            setLayout(new GridLayout());
            number = new Label(this, SWT.NONE);
            number.setLayoutData(new GridData(SWT.FILL, SWT.TOP, true, false));
            lines = new Composite(this, SWT.NONE);
            lines.setLayout(new GridLayout());
            call = new SquareButton(this, SWT.NONE);
            props.setValue(delivery);
        }

        @Override
        protected void render(Delivery delivery) {
            renders++;
            setText(number, delivery.getNumber());
            WidgetElement.setCSSClass(number, delivery.isLate() ? "late" : "");
            for (Control line : lines.getChildren()) {
                line.dispose();
            }
            delivery.getLines().forEach(line -> setText(new Label(lines, SWT.NONE), line));
        }

        @Override
        protected void applyStyles() {
            stylings++;
            Styles.apply(this, ".late { color: var(--color-danger); }");
        }
    }

    private static final Delivery FIRST = new Delivery("No 47", Arrays.asList("Soup", "Tea"), false);

    private static Display display;
    private Shell shell;
    private DeliveryCard card;

    @BeforeAll
    static void openDisplay() {
        display = new Display();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).build());
    }

    @AfterAll
    static void closeDisplay() {
        display.dispose();
    }

    @BeforeEach
    void open() {
        shell = new Shell(display);
        shell.setBackground(Styles.color("color.background"));
        card = new DeliveryCard(shell, FIRST);
        card.setSize(300, 200);
    }

    @AfterEach
    void close() {
        shell.dispose();
    }

    private void mouse(Control control, int type, int x, int y) {
        Event event = new Event();
        event.button = 1;
        event.count = 1;
        event.x = x;
        event.y = y;
        control.notifyListeners(type, event);
    }

    private void tap(Control control) {
        mouse(control, SWT.MouseDown, 1, 1);
        mouse(control, SWT.MouseUp, 1, 1);
    }

    /** Layouts put off by styling are done by the event loop. */
    private void settle() {
        while (display.readAndDispatch()) {
            assertFalse(shell.isDisposed());
        }
    }

    private RGB pixel(int x, int y) {
        Image image = new Image(display, 300, 200);
        Event event = new Event();
        event.gc = new GC(image);
        card.notifyListeners(SWT.Paint, event);
        event.gc.dispose();
        ImageData data = image.getImageData();
        image.dispose();

        return data.palette.getRGB(data.getPixel(x, y));
    }

    private RGB color(String name) {
        return Styles.color("color." + name).getRGB();
    }

    @Test
    void showsItsDataAndFollowsIt() {
        assertEquals("No 47", card.number.getText());
        assertEquals(2, card.lines.getChildren().length);
        card.props.setValue(new Delivery("No 48", Collections.singletonList("Steak"), true));
        assertEquals("No 48", card.number.getText());
        assertEquals("Steak", ((Label) card.lines.getChildren()[0]).getText());
        assertEquals(color("danger"), card.number.getForeground().getRGB());
    }

    @Test
    void theSameObjectCostsNothingAndTheSameLookIsNotStyledAgain() {
        int renders = card.renders;
        card.props.setValue(FIRST);
        assertEquals(renders, card.renders);
        card.props.setValue(new Delivery("No 50", Collections.emptyList(), false));
        int stylings = card.stylings;
        card.props.setValue(new Delivery("No 51", Collections.emptyList(), false));
        assertEquals(renders + 2, card.renders);
        assertEquals(stylings, card.stylings);
    }

    @Test
    void newWidgetsAreStyled() {
        card.props.setValue(new Delivery("No 47", Arrays.asList("Soup", "Tea", "Bread"), false));
        for (Control line : card.lines.getChildren()) {
            assertEquals(-Styles.pixels("text.body"), line.getFont().getFontData()[0].data.lfHeight);
        }
    }

    @Test
    void aTapAnywhereIsATapOnTheCard() {
        List<Delivery> taps = new ArrayList<>();
        card.onTap(taps::add);
        tap(card);
        tap(card.number);
        tap(card.lines);
        tap(card.lines.getChildren()[1]);
        assertEquals(Collections.nCopies(4, FIRST), taps);
        mouse(card.number, SWT.MouseDown, 1, 1);
        mouse(card.number, SWT.MouseUp, 1, -5);
        tap(card.call);
        assertEquals(4, taps.size(), "neither a finger that slid off nor a button inside");
    }

    @Test
    void aLongTapIsNotATapAsWell() throws InterruptedException {
        List<String> events = new ArrayList<>();
        card.onTap(delivery -> events.add("tap"));
        card.onLongTap(delivery -> events.add("long " + delivery.getNumber()));
        mouse(card.number, SWT.MouseDown, 1, 1);
        long end = System.currentTimeMillis() + 5000;
        while (events.isEmpty() && System.currentTimeMillis() < end) {
            if (!display.readAndDispatch()) {
                Thread.sleep(5);
            }
        }
        mouse(card.number, SWT.MouseUp, 1, 1);
        assertEquals(Collections.singletonList("long No 47"), events);
        tap(card);
        card.number.notifyListeners(SWT.MenuDetect, new Event());
        assertEquals(Arrays.asList("long No 47", "tap", "long No 47"), events);
    }

    @Test
    void theListenerMayDisposeTheCard() {
        card.onTap(delivery -> card.dispose());
        tap(card.number);
        assertTrue(card.isDisposed());
    }

    @Test
    void everyStateHasItsLook() {
        assertEquals(color("card"), pixel(100, 100));
        assertEquals(color("background"), pixel(0, 0), "round corners show what is behind");
        assertEquals(color("card"), pixel(1, 100), "no border at rest");
        mouse(card.number, SWT.MouseDown, 1, 1);
        assertEquals(color("selected"), pixel(100, 100));
        mouse(card.number, SWT.MouseUp, 1, -5);
        assertEquals(color("card"), pixel(100, 100));
        card.selected.setValue(true);
        assertEquals(color("accent"), pixel(1, 100));
        card.selected.setValue(false);
        card.setEnabled(false);
        assertEquals(color("disabled"), pixel(100, 100));
        assertEquals(color("on-disabled"), card.number.getForeground().getRGB());
        card.setEnabled(true);
        assertEquals(color("card"), pixel(100, 100));
    }

    @Test
    void aLongTextIsCutAndComesBackWithTheWidth() {
        String text = "No 47 & a very long name of the street where the client lives";
        card.props.setValue(new Delivery(text, Collections.emptyList(), false));
        settle();
        assertTrue(card.number.getSize().x > 200, "the cut goes by the new width");
        assertTrue(card.number.getText().endsWith("\u2026"), card.number.getText());
        card.setSize(1200, 200);
        settle();
        assertEquals(text.replace("&", "&&"), card.number.getText());
        card.setSize(200, 200);
        settle();
        assertTrue(card.number.getText().endsWith("\u2026"));
    }

    @Test
    void theTilesViewerShowsCards() {
        TilesViewer<DeliveryCard> viewer = new TilesViewer<>(shell, SWT.NONE);
        shell.setSize(900, 700);
        shell.notifyListeners(SWT.Resize, new Event());
        viewer.setRowCount(2);
        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setControlProvider((parent, data) -> new DeliveryCard(parent, (Delivery) data));
        viewer.setInput(IntStream.range(0, 20)
                .mapToObj(i -> new Delivery("No " + i, Collections.emptyList(), false)).toArray());
        assertEquals(20, viewer.getControls().size());
        assertTrue(viewer.getItemCount() > 1);
        DeliveryCard third = viewer.getControls().get(3);
        assertEquals("No 3", third.number.getText());
        assertTrue(third.getSize().x >= third.computeSize(SWT.DEFAULT, SWT.DEFAULT).x);
    }
}
