package ua.wildwinner.cyankitty.photobutton;

import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A menu page of 40 buttons with photos, painted by Windows in a real window: transparent, but on the desktop, off it nothing is painted. */
class PhotoButtonSpeedTest {

    private static final int BUTTONS = 40;
    private static final int FRAMES = 30;
    private static final int REPAINT_MS = 50;
    private static final int NEW_PAGE_MS = 300;
    private static final double STYLING_MS = 30;

    private final List<PhotoButton> buttons = new ArrayList<>();
    private Display display;
    private Shell shell;
    private int paints;

    @BeforeEach
    void openPage() {
        display = new Display();
        shell = new Shell(display, SWT.NO_TRIM | SWT.TOOL | SWT.NO_FOCUS);
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(67).build());
        for (int i = 0; i < BUTTONS; i++) {
            PhotoButton button = new PhotoButton(shell, SWT.NONE);
            button.setText("Grilled vegetables with sauce " + i);
            button.setNote(i % 9 == 0 ? "Stop" : "120.00", i % 9 == 0);
            button.setBadge(i % 4 == 0 ? "2" : "");
            button.setEnabled(i % 9 != 0);
            button.setBounds(i % 8 * 190, i / 8 * 112, 180, 100);
            button.addListener(SWT.Paint, e -> paints++);
            buttons.add(button);
        }
        shell.setBounds(0, 0, 1520, 560);
        shell.setAlpha(0);
    }

    @AfterEach
    void close() {
        display.dispose();
    }

    @Test
    void aPageRepaintsWithoutADelayAndANewPageComesQuickly() {
        newPhotos(1);
        shell.setVisible(true);
        shell.update();
        repaint(5); // warm up

        double[] pages = new double[15];
        for (int i = 0; i < pages.length; i++) {
            newPhotos(i + 2);
            pages[i] = repaint(1)[0];
        }
        paints = 0;
        double[] frames = repaint(FRAMES);

        assertEquals(BUTTONS * FRAMES, paints, "Windows must really have painted every button every time");
        double[] styles = new double[15];
        for (int i = 0; i < styles.length; i++) {
            long start = System.nanoTime();
            Styles.apply(shell);
            styles[i] = (System.nanoTime() - start) / 1e6;
        }
        System.out.printf("%d buttons with photos: repaint %.1f ms, new page %.1f ms, styling %.1f ms (best)%n",
                BUTTONS, best(frames), best(pages), best(styles));
        assertTrue(best(frames) < REPAINT_MS, "repaint took " + best(frames) + " ms");
        assertTrue(best(pages) < NEW_PAGE_MS, "a new page took " + best(pages) + " ms");
        assertTrue(best(styles) < STYLING_MS, "styling took " + best(styles) + " ms");
    }

    private double[] repaint(int times) {
        double[] took = new double[times];
        for (int i = 0; i < times; i++) {
            long start = System.nanoTime();
            buttons.forEach(button -> {
                button.redraw();
                button.update();
            });
            took[i] = (System.nanoTime() - start) / 1e6;
        }
        return took;
    }

    /** 400 x 300 each, as photos of dishes usually are; noise, so that nothing is cheaper than real. */
    private void newPhotos(int seed) {
        Random random = new Random(seed);
        ImageData data = new ImageData(400, 300, 24, new PaletteData(0xFF0000, 0xFF00, 0xFF));
        random.nextBytes(data.data);
        buttons.forEach(button -> button.setPhoto(new Image(display, data)));
    }

    /** The best time and not the middle one: other programs can only make it worse. */
    private double best(double[] values) {
        return Arrays.stream(values).min().getAsDouble();
    }
}
