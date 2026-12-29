package ua.wildwinner.cyankitty.toast;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class ToastShellTest {

    private static Display display;

    @BeforeAll
    static void start() {
        display = new Display();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).build());
    }

    @AfterAll
    static void stop() {
        display.dispose();
    }

    @AfterEach
    void close() {
        for (Shell shell : display.getShells()) {
            shell.dispose();
        }
    }

    private static ToastShell show(String text) {
        return new ToastShell(Toast.builder().message(text).type(ToastType.INFO).duration(1000).build(), () -> { }, null);
    }

    private static Label label(String text) {
        return Arrays.stream(display.getShells()).flatMap(shell -> Arrays.stream(shell.getChildren()))
                .filter(Label.class::isInstance).map(Label.class::cast).filter(label -> label.getText().equals(text))
                .findFirst().orElseThrow(AssertionError::new);
    }

    /** The text is most of it. */
    @Test
    void aTapOnTheTextClosesIt() {
        ToastShell toast = show("Done");
        label("Done").notifyListeners(SWT.MouseDown, new Event());
        assertFalse(toast.isDisposed(), "the finger would be lifted over what is under it");
        label("Done").notifyListeners(SWT.MouseUp, new Event());
        assertTrue(toast.isDisposed());
    }

    /** Between the box and its shadow there is no edge, and none of the screen in it. */
    @Test
    void theCornersAreSmoothAndTheRestShowsThrough() {
        ToastShell toast = show("Done");
        int width = display.getShells()[0].getSize().x;
        int[] picture = toast.picture();
        int height = picture.length / width;
        int edge = Styles.pixels("toast.shadow") + Styles.pixels("toast.shadow.offset");
        assertTrue(picture[0] >>> 24 < 3, "the corner of the window");
        assertEquals(0xFFFFFFFF, picture[(edge + 1) * width + width / 2], "the box");
        int below = picture[(height - edge) * width + width / 2];
        assertEquals(0, below & 0xFFFFFF, "the shadow is black");
        assertTrue(below >>> 24 > 10 && below >>> 24 < 60, "the shadow: " + (below >>> 24));
        int[] smooth = Arrays.stream(picture, edge * width + edge, edge * width + edge + Styles.pixels("radius"))
                .map(pixel -> pixel & 0xFF).filter(white -> white > 0 && white < 255).toArray();
        assertTrue(smooth.length > 0, "steps in the corner");
        assertTrue(Arrays.stream(picture).anyMatch(pixel -> pixel >>> 24 == 255 && (pixel & 0xFF) < 100), "the text");
        for (int pixel : picture) {
            assertTrue((pixel & 0xFF) <= pixel >>> 24, "colours are multiplied by the alpha");
        }
    }

    /** Without the room for the shadow around it. */
    private static Rectangle box(Shell shell) {
        int edge = Styles.pixels("toast.shadow") + Styles.pixels("toast.shadow.offset");
        Rectangle bounds = shell.getBounds();
        return new Rectangle(bounds.x + edge, bounds.y + edge, bounds.width - 2 * edge, bounds.height - 2 * edge);
    }

    @Test
    void aLongTextGoesOnBelow() {
        show("Done");
        int height = display.getShells()[0].getSize().y;
        show("The runner is not printed on the printer of the kitchen, " + "the dishes are not sent and stay in the bill ".concat("until it is on"));
        Rectangle box = box(Arrays.stream(display.getShells()).max(java.util.Comparator.comparingInt(s -> s.getSize().x)).get());
        assertTrue(box.width <= Styles.pixels("toast.width"), "too wide: " + box);
        assertTrue(box.height > height - 2 * (Styles.pixels("toast.shadow") + Styles.pixels("toast.shadow.offset")), "cut: " + box);
    }

    @Test
    void theyStandAGapApart() {
        show("First");
        show("Second");
        Rectangle first = box(display.getShells()[0]);
        Rectangle second = box(display.getShells()[1]);
        int upper = Math.min(first.y, second.y);
        assertEquals(upper + first.height + Styles.pixels("gap"), Math.max(first.y, second.y));
        assertTrue(first.height >= 48, "a finger hits it: " + first.height);
    }

    @Test
    void aNewOneCoversNoneOfThoseShown() {
        ToastShell first = show("First");
        show("Second\nin two lines");
        show("Third");
        first.hideAndDispose();
        show("Fourth");
        show("Fifth");
        Shell[] shells = display.getShells();
        assertEquals(4, shells.length);
        for (Shell one : shells) {
            for (Shell other : shells) {
                Rectangle bounds = box(one);
                assertTrue(one == other || !bounds.intersects(box(other)), bounds + " and " + box(other));
            }
        }
    }
}
