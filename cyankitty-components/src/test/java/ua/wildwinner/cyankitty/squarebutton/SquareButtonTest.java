package ua.wildwinner.cyankitty.squarebutton;

import ua.wildwinner.cyankitty.css.SwtStandaloneCss;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class SquareButtonTest {

    private static final String CSS = ".square { border-radius: 0; } .pill { border-radius: 1000px; }"
            + ".thick { border-width: 4px; border-color: #FF0000; }"
            // written as in the old sheets
            + ".old { clicked-color: #111111 #111111 #FF0000 #FFFFFF; background-color: #808080 #808080 #FF0000 #000000; }"
            + ".gradient { background-color: #FF0000 #0000FF #000000 #000000; }";

    private static Display display;
    private Shell shell;
    private int selections;

    @BeforeAll
    static void openDisplay() {
        display = new Display();
    }

    @AfterAll
    static void closeDisplay() {
        display.dispose();
    }

    @BeforeEach
    void open() {
        terminal(1920, 1080, 67);
    }

    @AfterEach
    void close() {
        shell.dispose();
    }

    private void terminal(int width, int height, int finger) {
        Styles.use(Theme.builder(display).screen(width, height).finger(finger).build());
        shell = new Shell(display);
    }

    @Test
    void anyButtonHasABadge() {
        SquareButton button = button("", "Receipts");
        button.setSize(button.computeSize(SWT.DEFAULT, SWT.DEFAULT));
        int width = button.getSize().x;
        RGB accent = Styles.color("color.accent").getRGB();
        assertEquals(0, count(button, accent));
        button.setBadge("3");
        assertTrue(count(button, accent) > 50);
        assertEquals(width, button.computeSize(SWT.DEFAULT, SWT.DEFAULT).x, "it lies over the button");
        button.setBadge("");
        assertEquals(0, count(button, accent));
        assertThrows(IllegalArgumentException.class, () -> button.setBadge(null));
    }

    /** In the right upper quarter. */
    private int count(SquareButton button, RGB color) {
        Point size = button.getSize();
        Image image = new Image(display, size.x, size.y);
        Event event = new Event();
        event.gc = new GC(image);
        button.notifyListeners(SWT.Paint, event);
        event.gc.dispose();
        ImageData data = image.getImageData();
        image.dispose();
        int count = 0;
        for (int y = 0; y < size.y / 2; y++) {
            for (int x = size.x / 2; x < size.x; x++) {
                count += data.palette.getRGB(data.getPixel(x, y)).equals(color) ? 1 : 0;
            }
        }

        return count;
    }

    private SquareButton button(String cssClass, String text) {
        return button(SWT.CENTER, cssClass, text);
    }

    private SquareButton button(int style, String cssClass, String text) {
        SquareButton button = new SquareButton(shell, style);
        WidgetElement.setCSSClass(button, cssClass);
        button.setText(text);
        button.addListener(SWT.Selection, e -> selections++);
        Styles.apply(button, CSS);
        button.setSize(button.computeSize(SWT.DEFAULT, SWT.DEFAULT));

        return button;
    }

    /** 0xRRGGBB */
    private int color(String variable) {
        return rgb(Styles.color("color." + variable).getRGB());
    }

    private int rgb(RGB rgb) {
        return rgb.red << 16 | rgb.green << 8 | rgb.blue;
    }

    private double contrast(RGB one, RGB other) {
        double a = luminance(one);
        double b = luminance(other);

        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private double luminance(RGB rgb) {
        return 0.2126 * linear(rgb.red) + 0.7152 * linear(rgb.green) + 0.0722 * linear(rgb.blue);
    }

    private double linear(int channel) {
        double value = channel / 255.0;

        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private void fire(SquareButton button, int type, int x, int y, char character) {
        Event event = new Event();
        event.button = 1;
        event.count = 1;
        event.x = x;
        event.y = y;
        event.character = character;
        button.notifyListeners(type, event);
    }

    /** The colour left of the text. */
    private int fillOf(SquareButton button) {
        return pixel(button, 10, button.getSize().y / 2);
    }

    /** Paints the button and answers the colour at a point. */
    private int pixel(SquareButton button, int x, int y) {
        Point size = button.getSize();
        Image image = new Image(display, size.x, size.y);
        GC gc = new GC(image);
        gc.setFont(button.getFont()); // as SWT hands it to a paint listener
        Event event = new Event();
        event.gc = gc;
        button.notifyListeners(SWT.Paint, event);
        ImageData data = image.getImageData();
        RGB rgb = data.palette.getRGB(data.getPixel(x, y));
        gc.dispose();
        image.dispose();
        return rgb(rgb);
    }

    /** Left half red, right half blue. */
    private Image twoColours(int width, int height) {
        Image image = new Image(display, width, height);
        GC gc = new GC(image);
        gc.setBackground(display.getSystemColor(SWT.COLOR_RED));
        gc.fillRectangle(0, 0, width / 2, height);
        gc.setBackground(display.getSystemColor(SWT.COLOR_BLUE));
        gc.fillRectangle(width / 2, 0, width - width / 2, height);
        gc.dispose();
        return image;
    }

    @ParameterizedTest
    @CsvSource({
            // class, rest, under the finger, checked
            ",             card,        selected,       header",
            "on-card,      surface,     selected,       header",
            "delete,       surface,     selected,       header",
            "primary,      accent,      accent-pressed, header",
            "irreversible, danger,      header,         header",
            "chosen,       header,      accent-pressed, header",
            "super-group,  super-group, selected,       header",
            "group,        group,       selected,       header"})
    void everyStateHasItsColour(String cssClass, String rest, String pressed, String checked) {
        SquareButton button = button(SWT.TOGGLE, cssClass == null ? "" : cssClass, "Pay");
        assertEquals(color(rest), fillOf(button), "rest");
        fire(button, SWT.MouseEnter, 5, 5, '\0');
        assertEquals(color(rest), fillOf(button), "a finger has no hover");
        fire(button, SWT.MouseDown, 5, 5, '\0');
        assertEquals(color(pressed), fillOf(button), "pressed");
        fire(button, SWT.MouseUp, 5, -5, '\0');
        assertEquals(color(rest), fillOf(button), "released");
        button.setSelection(true);
        assertEquals(color(checked), fillOf(button), "checked");
        button.setSelection(false);
        button.setEnabled(false);
        assertEquals(color("disabled"), fillOf(button), "disabled");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "on-card", "delete", "primary", "irreversible", "chosen", "super-group", "group"})
    void theTextIsReadableInEveryState(String cssClass) {
        SquareButton button = button(SWT.TOGGLE, cssClass, "Pay");
        checkContrast(button, "rest");
        fire(button, SWT.MouseDown, 5, 5, '\0');
        checkContrast(button, "pressed");
        button.setSelection(true);
        checkContrast(button, "checked");
        button.setEnabled(false);
        checkContrast(button, "disabled");
    }

    private void checkContrast(SquareButton button, String state) {
        Color[] colors = button.getCurrentColors();
        double contrast = contrast(colors[3].getRGB(), colors[0].getRGB());
        assertTrue(contrast >= 4.5, state + ": " + contrast);
    }

    @Test
    void oldSheetsLookAsTheyDid() throws Exception {
        SquareButton button = new SquareButton(shell, SWT.NONE);
        WidgetElement.setCSSClass(button, "old");
        SwtStandaloneCss.applyStyle(button, CSS);
        button.setSize(100, 60);
        assertEquals(0x808080, fillOf(button));
        fire(button, SWT.MouseEnter, 5, 5, '\0');
        assertEquals(0x80 * 0.9, fillOf(button) & 0xFF, 2, "darkens by itself under the mouse");
        fire(button, SWT.MouseDown, 5, 5, '\0');
        assertEquals(0x111111, fillOf(button), "in whatever order the sheet has them");
    }

    /** For who works with keys; a frame after every tap would be noise. */
    @ParameterizedTest
    @ValueSource(strings = {"", "on-card", "primary", "irreversible", "chosen"})
    void theFocusIsSeenOnlyAfterAKey(String cssClass) {
        SquareButton button = button(cssClass, "Pay");
        int rest = fillOf(button);
        int y = button.getSize().y / 2;
        fire(button, SWT.MouseDown, 5, 5, '\0');
        fire(button, SWT.FocusIn, 0, 0, '\0');
        fire(button, SWT.MouseUp, 5, -5, '\0');
        assertEquals(rest, pixel(button, 1, y), "tapped");
        fire(button, SWT.FocusOut, 0, 0, '\0');
        fire(button, SWT.FocusIn, 0, 0, '\0');
        int right = button.getSize().x - 1;
        int bottom = button.getSize().y - 1;
        int x = right / 2;
        for (int depth = 0; depth < 3; depth++) {
            int left = pixel(button, depth, y);
            assertEquals(color(depth < 2 ? "text" : "card"), left, "the frame goes along the edge, " + depth);
            assertEquals(left, pixel(button, right - depth, y), "shifted aside, " + depth);
            assertEquals(left, pixel(button, x, depth), "above, " + depth);
            assertEquals(left, pixel(button, x, bottom - depth), "shifted down, " + depth);
        }
        assertEquals(rest, pixel(button, 4, y), "the rest of the button");
    }

    @Test
    void theFillMayBeAGradient() {
        SquareButton button = button("gradient", "");
        int middle = button.getSize().x / 2;
        assertTrue((pixel(button, middle, 5) >> 16) > 0xC0);
        assertTrue((pixel(button, middle, button.getSize().y - 5) & 0xFF) > 0xC0);
    }

    @Test
    void slidingTheFingerOffCancels() {
        SquareButton button = button("", "Pay");
        fire(button, SWT.MouseDown, 5, 5, '\0');
        fire(button, SWT.MouseUp, 5, -20, '\0');
        assertEquals(0, selections);
    }

    @Test
    void spaceAndEnterPressOtherKeysDoNot() {
        SquareButton button = button("", "Pay");
        fire(button, SWT.KeyDown, 0, 0, ' ');
        fire(button, SWT.KeyDown, 0, 0, SWT.CR);
        fire(button, SWT.KeyDown, 0, 0, 'a');
        assertEquals(2, selections);
    }

    @Test
    void disabledIgnoresFingerAndKeyboard() {
        SquareButton button = button("primary", "Pay");
        button.setEnabled(false);
        fire(button, SWT.MouseDown, 5, 5, '\0');
        fire(button, SWT.MouseUp, 5, 5, '\0');
        fire(button, SWT.KeyDown, 0, 0, ' ');
        assertEquals(0, selections);
    }

    @Test
    void theListenerMayDisposeTheButton() {
        SquareButton button = button("", "Close");
        button.addListener(SWT.Selection, e -> button.dispose());
        fire(button, SWT.MouseDown, 5, 5, '\0');
        fire(button, SWT.MouseUp, 5, 5, '\0');
        assertTrue(button.isDisposed());
    }

    @Test
    void firesOnceWhenTheFingerIsLiftedOverIt() {
        SquareButton button = button("", "Pay");
        fire(button, SWT.MouseDown, 5, 5, '\0');
        assertEquals(0, selections);
        fire(button, SWT.MouseUp, 5, 5, '\0');
        assertEquals(1, selections);
    }

    @Test
    void aLongTextWidensTheButton() {
        assertTrue(button("", "Print and close the bill").getSize().x
                > button("", "OK").getSize().x);
    }

    @ParameterizedTest
    @CsvSource({"1024,768,40", "1280,800,71", "1920,1080,43", "1920,1080,67", "2560,1440,51"})
    void isNeverSmallerThanTheFinger(int width, int height, int finger) {
        shell.dispose();
        terminal(width, height, finger);
        Point size = button("", "").getSize();
        assertTrue(size.x >= finger && size.y >= finger, size.toString());
    }

    @Test
    void aNarrowButtonAsksForMoreHeightWhenItWraps() {
        String text = "Print and close the bill of the table";
        assertTrue(button(SWT.WRAP, "", text).computeSize(130, SWT.DEFAULT).y > Styles.pixels("button"));
        assertEquals(Styles.pixels("button"), button(SWT.NONE, "", text).computeSize(130, SWT.DEFAULT).y);
    }

    @Test
    void aNewTextOrImageIsMeasuredAgain() {
        SquareButton button = button("", "OK");
        int before = button.computeSize(SWT.DEFAULT, SWT.DEFAULT, false).x;
        button.setText("Print and close the bill");
        int longer = button.computeSize(SWT.DEFAULT, SWT.DEFAULT, false).x;
        assertTrue(longer > before);
        button.setImage(twoColours(48, 48));
        assertTrue(button.computeSize(SWT.DEFAULT, SWT.DEFAULT, false).x > longer);
    }

    @ParameterizedTest
    @ValueSource(strings = {"crop", "stretch", "tile"})
    void thePictureKeepsTheRoundCorners(String fit) {
        int style = fit.equals("crop") ? BaseSquareButton.BG_IMAGE_CROP
                : fit.equals("tile") ? BaseSquareButton.BG_IMAGE_TILE : BaseSquareButton.BG_IMAGE_STRETCH;
        shell.setBackground(Styles.color("color.background"));
        for (String cssClass : new String[]{"", "square"}) {
            SquareButton button = button(cssClass, "Pay");
            button.setSize(200, 80);
            button.setBackgroundImage(twoColours(style == BaseSquareButton.BG_IMAGE_CROP ? 200 : 30, 80));
            button.setBackgroundImageStyle(style);
            assertEquals(cssClass.isEmpty() ? color("background") : 0xFF0000, pixel(button, 0, 0));
            assertEquals(0xFF0000, pixel(button, 0, 40), "up to the edge");
            int corner = pixel(button, 199, 79);
            assertEquals(cssClass.isEmpty(), corner == color("background"), Integer.toHexString(corner));
            assertNotEquals(color("background"), pixel(button, 100, 0));
        }
    }

    @Test
    void aWideButtonIsTiledToTheEnd() {
        SquareButton button = button("square", "");
        button.setSize(400, 60);
        button.setBackgroundImage(twoColours(40, 40));
        button.setBackgroundImageStyle(BaseSquareButton.BG_IMAGE_TILE);
        for (int x = 0; x < 400; x += 40) {
            assertEquals(0xFF0000, pixel(button, x + 5, 50), "red at " + x);
            assertEquals(0x0000FF, pixel(button, x + 35, 50), "blue at " + x);
        }
    }

    @Test
    void theBorderIsDrawnInsideTheButton() {
        SquareButton button = button("thick square", "Pay");
        assertEquals(0xFF0000, pixel(button, 1, 20));
        assertEquals(color("card"), pixel(button, 6, 20));
        assertEquals(0xFF0000, pixel(button, button.getSize().x - 2, button.getSize().y - 2));
    }

    @Test
    void aHugeRadiusMakesAPill() {
        shell.setBackground(Styles.color("color.background"));
        SquareButton button = button("pill", "Pay");
        assertEquals(color("background"), pixel(button, 5, 5));
        assertEquals(color("card"), pixel(button, 5, button.getSize().y / 2));
    }

    @Test
    void theListenerChoosesTheToggle() {
        SquareButton button = button(SWT.TOGGLE, "", "Pay");
        button.addListener(SWT.Selection, e -> button.setSelection(!button.getSelection()));
        fire(button, SWT.KeyDown, 0, 0, ' ');
        assertTrue(button.getSelection());
        assertEquals(color("header"), fillOf(button));
        fire(button, SWT.KeyDown, 0, 0, ' ');
        assertFalse(button.getSelection());
    }

    /** A quick second tap on a button is the same tap, on a toggle it is a change of mind. */
    @ParameterizedTest
    @CsvSource({"0, 1", "2, 2"})
    void onlyAToggleTakesAQuickSecondTap(int style, int expected) {
        SquareButton button = button(style, "", "Pay");
        int[] taps = {0};
        button.addListener(SWT.Selection, e -> taps[0]++);
        for (int count = 1; count <= 2; count++) {
            Event event = new Event();
            event.button = 1;
            event.count = count;
            event.x = event.y = 5;
            button.notifyListeners(SWT.MouseDown, event);
            button.notifyListeners(SWT.MouseUp, event);
        }
        assertEquals(expected, taps[0]);
    }

    @Test
    void withoutASheetItIsPlainButAlive() {
        SquareButton plain = new SquareButton(shell, SWT.NONE);
        plain.setText("Pay");
        SquareButton button = button("", "Pay");
        plain.setSize(plain.computeSize(SWT.DEFAULT, SWT.DEFAULT));
        Event event = new Event();
        event.gc = new GC(shell);
        plain.notifyListeners(SWT.Paint, event);
        event.gc.dispose();
        assertTrue(button.getSize().y >= plain.getSize().y);
    }

    @Test
    void paintsInAnySize() {
        SquareButton button = button(SWT.WRAP, "", "Print and close the bill");
        for (int size : new int[]{0, 1, 5, 12, 200}) {
            button.setSize(size, size);
            if (size > 0) {
                pixel(button, 0, 0);
            }
        }
    }

    @Test
    void theFontOfAStateDoesNotLeakIntoTheRest() {
        SquareButton button = new SquareButton(shell, SWT.NONE);
        Styles.apply(button, "SquareButton:hover { font-weight: bold; font-style: italic; }");
        assertEquals(SWT.NORMAL, button.getFont().getFontData()[0].getStyle());
    }
}
