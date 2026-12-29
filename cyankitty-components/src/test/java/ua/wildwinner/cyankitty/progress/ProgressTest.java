package ua.wildwinner.cyankitty.progress;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.*;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.locks.LockSupport;

import static org.junit.jupiter.api.Assertions.*;

class ProgressTest {

    private static Display display;
    private Shell shell;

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
        shell.setBounds(-20_000, -20_000, 1000, 300);
        shell.setVisible(true);
    }

    @AfterEach
    void close() {
        shell.dispose();
    }

    private ImageData paint(Control control) {
        Image image = new Image(display, control.getSize().x, control.getSize().y);
        Event event = new Event();
        event.gc = new GC(image);
        event.gc.setFont(control.getFont());
        event.gc.setBackground(control.getBackground());
        event.gc.fillRectangle(image.getBounds());
        control.notifyListeners(SWT.Paint, event);
        event.gc.dispose();
        ImageData data = image.getImageData();
        image.dispose();

        return data;
    }

    private void run(int milliseconds) {
        long end = System.currentTimeMillis() + milliseconds;
        while (System.currentTimeMillis() < end) {
            if (!display.readAndDispatch()) {
                LockSupport.parkNanos(5_000_000);
            }
        }
    }

    /** Null when there is none of that colour. */
    private Rectangle areaOf(ImageData data, String color) {
        RGB wanted = Styles.color(color).getRGB();
        Rectangle area = null;
        for (int y = 0; y < data.height; y++) {
            for (int x = 0; x < data.width; x++) {
                if (data.palette.getRGB(data.getPixel(x, y)).equals(wanted)) {
                    Rectangle point = new Rectangle(x, y, 1, 1);
                    area = area == null ? point : area.union(point);
                }
            }
        }

        return area;
    }

    @Test
    void theSpinnerTurnsWhileItIsSeen() {
        BusySpinner spinner = new BusySpinner(shell);
        spinner.pack();
        assertEquals(Styles.pixels("spinner"), spinner.getSize().x);
        ImageData first = paint(spinner);
        assertNotNull(areaOf(first, "color.accent"));
        assertNotNull(areaOf(first, "color.disabled-border"));
        run(200);
        ImageData second = paint(spinner);
        assertFalse(Arrays.equals(first.data, second.data), "it turns");
        spinner.setVisible(false);
        run(100);
        byte[] hidden = paint(spinner).data;
        run(200);
        assertArrayEquals(hidden, paint(spinner).data, "a hidden one stands still");
        spinner.setVisible(true);
        paint(spinner);
        run(200);
        assertFalse(Arrays.equals(hidden, paint(spinner).data), "and goes on when shown");
    }

    /** Wherever it waits it is a ring, not a white square: a coloured panel, a chosen card, a picture. */
    @Test
    void theSpinnerHasTheBackgroundOfWhatItStandsOn() {
        BusySpinner spinner = new BusySpinner(shell);
        spinner.setBounds(30, 30, spinner.getDiameter(), spinner.getDiameter());
        for (String color : new String[]{"color.background", "color.selected"}) {
            shell.setBackground(Styles.color(color));
            ImageData data = paint(spinner);
            assertEquals(Styles.color(color).getRGB(), data.palette.getRGB(data.getPixel(0, 0)), "the corner");
            assertEquals(Styles.color(color).getRGB(), data.palette.getRGB(data.getPixel(data.width / 2, data.height / 2)), "inside");
        }
        Image picture = new Image(display, 100, 100);
        GC gc = new GC(picture);
        gc.setBackground(display.getSystemColor(SWT.COLOR_RED));
        gc.fillRectangle(30, 30, 1, 1);
        gc.dispose();
        shell.setBackgroundImage(picture);
        ImageData data = paint(spinner);
        assertEquals(new RGB(255, 0, 0), data.palette.getRGB(data.getPixel(0, 0)), "the picture goes on under it");
        shell.setBackgroundImage(null);
        picture.dispose();
    }

    @Test
    void aSpinnerMayBeDisposedWhileTurning() {
        BusySpinner spinner = new BusySpinner(shell);
        spinner.pack();
        paint(spinner);
        spinner.dispose();
        run(100);
    }

    private WarnStepbar steps(int style, String first) {
        WarnStepbar steps = new WarnStepbar(shell, style);
        steps.setSteps(new String[]{first, "Cards", "Z report", "Done"});
        steps.setSize(700, steps.computeSize(SWT.DEFAULT, SWT.DEFAULT).y);
        steps.setCurrentStep(3);

        return steps;
    }

    /** Would fail if another version of Nebula put its circles elsewhere. */
    @ParameterizedTest
    @CsvSource({"0, Tables", "1024, Tables", "0, All the tables are closed", "1024, All the tables are closed"})
    void theWarningCoversTheCircleOfItsStep(int style, String first) {
        WarnStepbar steps = steps(style, first);
        RGB accent = Styles.color("color.accent").getRGB();
        ImageData plain = paint(steps);
        assertNull(areaOf(plain, "color.dialog-warning"));
        for (int index = 0; index < 3; index++) {
            steps.clearWarnings();
            steps.warnStep(index);
            assertEquals(Collections.singleton(index), steps.getWarnedSteps());
            ImageData warned = paint(steps);
            Rectangle mark = areaOf(warned, "color.dialog-warning");
            assertNotNull(mark);
            int middle = mark.x + mark.width / 2;
            int covered = 0;
            for (int y = mark.y; y < mark.y + mark.height; y++) {
                for (int x = middle - 10; x <= middle + 10; x++) {
                    assertNotEquals(accent, warned.palette.getRGB(warned.getPixel(x, y)), "nothing of the tick is left");
                    covered += plain.palette.getRGB(plain.getPixel(x, y)).equals(accent) ? 1 : 0;
                }
            }
            assertTrue(covered > 250, "it stands on the circle: " + covered);
        }
    }

    @Test
    void aStepOutOfRangeIsLeftOut() {
        WarnStepbar steps = steps(SWT.NONE, "Tables");
        steps.warnStep(7);
        assertNull(areaOf(paint(steps), "color.dialog-warning"));
    }

    @Test
    void theNamesOfTheStepsDoNotRunIntoTheCircles() {
        Theme usual = Styles.getTheme();
        Styles.use(Theme.builder(display).screen(2560, 1440).finger(120).build()); // the largest text
        try {
            WarnStepbar steps = steps(SWT.NONE, "Tables");
            GC gc = new GC(steps);
            int height = gc.textExtent("Tables").y;
            gc.dispose();
            assertTrue(height <= 26, "the circles begin 26 pixels lower, the text takes " + height);
        } finally {
            Styles.use(usual);
        }
    }
}
