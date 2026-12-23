package ua.wildwinner.cyankitty.photobutton;

import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PhotoButtonTest {

    private static final int RED = 0xFF0000;
    private static final int BLUE = 0x0000FF;

    private static Display display;
    private Shell shell;
    private PhotoButton button;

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
        shell = new Shell(display);
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).build());
        button = new PhotoButton(shell, SWT.NONE);
        button.setText("Steak");
        button.setSize(200, 100);
    }

    @AfterEach
    void close() {
        shell.dispose();
    }

    private int color(String variable) {
        RGB rgb = Styles.color("color." + variable).getRGB();

        return rgb.red << 16 | rgb.green << 8 | rgb.blue;
    }

    private ImageData paint() {
        Point size = button.getSize();
        Image image = new Image(display, size.x, size.y);
        GC gc = new GC(image);
        gc.setFont(button.getFont());
        Event event = new Event();
        event.gc = gc;
        button.notifyListeners(SWT.Paint, event);
        gc.dispose();
        ImageData data = image.getImageData();
        image.dispose();
        return data;
    }

    private int pixel(int x, int y) {
        ImageData data = paint();
        return rgb(data, x, y);
    }

    private int rgb(ImageData data, int x, int y) {
        RGB rgb = data.palette.getRGB(data.getPixel(x, y));
        return rgb.red << 16 | rgb.green << 8 | rgb.blue;
    }

    private boolean has(Rectangle area, int color) {
        ImageData data = paint();
        for (int y = area.y; y < area.y + area.height; y++) {
            for (int x = area.x; x < area.x + area.width; x++) {
                if (rgb(data, x, y) == color) {
                    return true;
                }
            }
        }
        return false;
    }

    private PhotoButton.Layout layout() {
        paint();
        return button.layout;
    }

    private Image photo(int width, int height, int color) {
        ImageData data = new ImageData(width, height, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        int[] line = new int[width];
        Arrays.fill(line, color);
        for (int y = 0; y < height; y++) {
            data.setPixels(0, y, width, line, 0);
        }
        return new Image(display, data);
    }

    @ParameterizedTest
    @CsvSource({"16384, 0,0,80,100", "131072, 120,0,80,100", "128, 0,0,200,55", "1024, 0,45,200,55", "4, 0,0,200,100"})
    void thePhotoTakesItsSide(int side, int x, int y, int width, int height) {
        button.setPhoto(photo(400, 300, RED), side);
        Rectangle place = layout().photoArea;
        assertEquals(new Rectangle(x, y, width, height), place);
        if (side != SWT.FILL) {
            assertFalse(place.intersects(button.layout.nameArea));
            assertEquals(RED, pixel(x + width / 2, y + height / 2));
        }
    }

    @Test
    void nameNoteAndBadgeDoNotMeet() {
        button.setText("Potatoes baked with bacon and onions");
        button.setNote("1 120.00");
        for (String badge : new String[]{"2", "12", "120"}) {
            button.setBadge(badge);
            PhotoButton.Layout layout = layout();
            assertFalse(layout.nameArea.intersects(layout.noteArea));
            assertFalse(layout.noteArea.intersects(layout.badgeArea));
            GC gc = new GC(shell);
            gc.setFont(layout.nameFont);
            int first = gc.stringExtent(layout.name.lines.get(0)).x;
            gc.dispose();
            assertTrue(layout.nameArea.x + first <= layout.badgeArea.x, "the first line stops before the badge");
            assertTrue(layout.badgeArea.x + layout.badgeArea.width <= 200);
            assertTrue(layout.badgeArea.width >= layout.badgeArea.height, "a circle or longer");
        }
    }

    @Test
    void aNameAloneIsInTheMiddleOfTheHeight() {
        Rectangle name = layout().nameArea;
        assertEquals(50, name.y + name.height / 2, 1);
        button.setNote("120.00");
        assertTrue(layout().nameArea.y < 10);
    }

    @Test
    void aNoteOnThePhotoLeavesTheHeightToTheName() {
        button.setSize(200, 60);
        button.setText("Potatoes baked with bacon");
        button.setPhoto(photo(400, 300, RED));
        button.setNote("95.00");
        int below = layout().name.lines.size();
        button.setNoteOnPhoto(true);
        assertTrue(layout().name.lines.size() > below);
        Rectangle note = button.layout.noteArea;
        assertEquals(note, note.intersection(button.layout.photoArea));
        assertEquals(color("card"), pixel(note.x + note.width - 1, note.y + 1));
        assertTrue(note.x >= 4 && note.y + note.height <= 56, "off the rounded corner");
    }

    @Test
    void aNameThatDoesNotFitIsSetSmallerBeforeItIsCut() {
        assertSame(button.getFont(), layout().nameFont);
        button.setText("Potatoes baked with bacon, onions and rosemary, sauce");
        button.setNote("95.00");
        assertTrue(layout().name.whole, button.layout.name.lines.toString());
        assertTrue(button.layout.nameFont.getFontData()[0].data.lfHeight
                > button.getFont().getFontData()[0].data.lfHeight, "lfHeight is negative, so smaller");
    }

    @Test
    void aNameThatNeverFitsIsCutAtTheCaptionSize() {
        char[] endless = new char[300];
        Arrays.fill(endless, 'w');
        button.setText(new String(endless));
        assertFalse(layout().name.whole);
        assertTrue(button.layout.name.lines.get(0).endsWith("\u2026"));
        assertEquals(-Styles.pixels("text.caption"), button.layout.nameFont.getFontData()[0].data.lfHeight);
    }

    @Test
    void aNameMayBreakAfterAHyphen() {
        button.setSize(100, 100);
        button.setText("Lula-kebab");
        assertEquals(Arrays.asList("Lula-", "kebab"), layout().name.lines);
    }

    @Test
    void disabledFadesThePhotoButNotTheNote() {
        button.setPhoto(photo(400, 300, RED));
        button.setNote("Stop", true);
        assertEquals(RED, pixel(40, 50));
        button.setEnabled(false);
        int faded = pixel(40, 50);
        assertEquals(faded >> 16, faded >> 8 & 0xFF, 8, "grey: " + Integer.toHexString(faded));
        assertEquals(color("surface"), pixel(195, 50));
        assertTrue(has(button.layout.noteArea, color("danger")));
        button.setEnabled(true);
        assertEquals(RED, pixel(40, 50));
    }

    @Test
    void theBadgeIsInTheAccentColour() {
        button.setBadge("2");
        assertTrue(has(layout().badgeArea, color("accent")));
        button.setBadge("");
        assertTrue(layout().badgeArea.isEmpty());
        assertFalse(has(new Rectangle(150, 0, 50, 30), color("accent")));
    }

    @Test
    void aWhiteNameIsReadableOverTheWhitestPhoto() {
        button.setPhoto(photo(400, 300, 0xFFFFFF), SWT.FILL);
        int behind = pixel(150, 8);
        assertTrue((behind & 0xFF) < 0x76, "white on it has a contrast over 4.5: " + Integer.toHexString(behind));
    }

    @Test
    void aTogglePhotoButtonTakesTheChosenLook() {
        PhotoButton group = new PhotoButton(shell, SWT.TOGGLE);
        WidgetElement.setCSSClass(group, "super-group");
        Styles.apply(group);
        group.addListener(SWT.Selection, e -> group.setSelection(!group.getSelection()));
        group.setText("Kitchen");
        group.setSize(200, 100);
        button = group;
        assertEquals(color("super-group"), pixel(190, 50));
        Event space = new Event();
        space.character = ' ';
        group.notifyListeners(SWT.KeyDown, space);
        assertTrue(group.getSelection());
        assertEquals(color("header"), pixel(190, 50));
    }

    @Test
    void anotherPhotoReplacesTheFirstAndNullTakesItAway() {
        button.setPhoto(photo(400, 300, RED));
        assertEquals(RED, pixel(40, 50));
        button.setPhoto(photo(400, 300, BLUE));
        assertEquals(BLUE, pixel(40, 50));
        button.setPhoto(null);
        assertEquals(color("card"), pixel(190, 50));
        assertTrue(layout().photoArea.isEmpty());
    }

    @Test
    void thePhotoFollowsTheSizeOfThePhotoButton() {
        button.setPhoto(photo(400, 300, RED));
        paint();
        button.setSize(400, 150);
        assertEquals(RED, pixel(155, 140));
    }

    @Test
    void theCallersPhotoIsLeftAlone() {
        Image photo = photo(400, 300, RED);
        button.setPhoto(photo);
        paint();
        button.dispose();
        assertFalse(photo.isDisposed());
    }

    @Test
    void aPhotoIsCutEvenlyAndNotSquashed() {
        ImageData wide = new ImageData(400, 100, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        for (int y = 0; y < 100; y++) {
            for (int x = 0; x < 400; x++) {
                wide.setPixel(x, y, x < 140 || x >= 260 ? RED : BLUE);
            }
        }
        ImageData ready = new Photo(wide).fit(100, 100, new int[4], 1, 0, false);
        assertEquals(BLUE, ready.getPixel(1, 50));
        assertEquals(BLUE, ready.getPixel(98, 50));
    }

    @Test
    void shrinkingMixesThePixelsInsteadOfDroppingThem() {
        ImageData chess = new ImageData(200, 200, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        for (int y = 0; y < 200; y++) {
            for (int x = 0; x < 200; x++) {
                chess.setPixel(x, y, (x + y) % 2 == 0 ? 0xFFFFFF : 0);
            }
        }
        ImageData ready = new Photo(chess).fit(50, 50, new int[4], 1, 0, false);
        assertEquals(128, ready.getPixel(25, 25) & 0xFF, 1);
    }

    @Test
    void transparentPhotosAndPalettesAreUnderstood() {
        ImageData glass = new ImageData(10, 10, 8, new PaletteData(new RGB(255, 0, 0), new RGB(0, 0, 255)));
        glass.transparentPixel = 0;
        glass.setPixel(5, 5, 1);
        ImageData ready = new Photo(glass).fit(10, 10, new int[4], 1, 0, false);
        assertEquals(0, ready.getAlpha(0, 0));
        assertEquals(255, ready.getAlpha(5, 5));
        assertEquals(BLUE, ready.getPixel(5, 5));

        ImageData half = new ImageData(10, 10, 32, new PaletteData(0xFF00, 0xFF0000, 0xFF000000));
        half.alphaData = new byte[100];
        Arrays.fill(half.alphaData, (byte) 128);
        assertEquals(128, new Photo(half).fit(10, 10, new int[4], 1, 0, false).getAlpha(5, 5));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 5, 20, 40})
    void paintsHoweverSmall(int size) {
        button.setPhoto(photo(400, 300, RED));
        button.setNote("95.00");
        button.setBadge("12");
        button.setSize(size, size);
        paint();
    }

    @Test
    void refusesNonsense() {
        assertThrows(IllegalArgumentException.class, () -> button.setPhoto(null, SWT.CENTER));
        assertThrows(IllegalArgumentException.class, () -> button.setNote(null));
        assertThrows(IllegalArgumentException.class, () -> button.setBadge(null));
    }
}
