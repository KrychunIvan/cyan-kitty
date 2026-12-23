package ua.wildwinner.cyankitty.theme;

import org.eclipse.swt.widgets.Display;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The values of theme.css. */
class DesignSystemTest {

    private Display display;

    @BeforeEach
    void open() {
        display = new Display();
    }

    @AfterEach
    void close() {
        display.dispose();
    }

    private Theme theme(int width, int height, int finger, double textScale) {
        display.dispose();
        display = new Display();

        return Theme.builder(display).screen(width, height).finger(finger)
                .variable("--text-scale", String.valueOf(textScale)).build();
    }

    /** Ten real screens, the finger is 12 mm. */
    @ParameterizedTest(name = "{0}x{1} finger {2}")
    @CsvSource({
            // width, height, finger, body, caption, title, action, sum, gap, margin, button, pay, row, icon
            "1280, 800,71, 21,17,25,29,59,12,12,71,107,62,32",
            "1024, 768,50, 15,13,18,21,42, 8, 8,50,100,44,23",
            "1920,1080,78, 23,18,28,32,64,12,12,78,117,69,35",
            "1024, 768,40, 14,13,17,20,39, 8, 8,40, 80,35,21",
            "1366, 768,47, 14,13,17,20,39, 8, 8,47, 94,41,21",
            "1920,1080,67, 20,16,24,28,56,12,12,67,134,59,30",
            "1280,1024,46, 14,13,17,20,39, 8, 8,46, 92,40,21",
            "1920,1080,48, 20,16,24,28,56, 8,16,60,134,42,30",
            "1920,1080,43, 18,14,22,25,50, 8,16,54,120,38,27",
            "2560,1440,51, 21,17,25,29,59, 8,16,64,143,45,32"})
    void sizesFollowTheFingerAndTheScreen(int width, int height, int finger, int body, int caption, int title, int action,
                                          int sum, int gap, int margin, int button, int pay, int row, int icon) {
        Theme theme = theme(width, height, finger, 1);
        assertEquals(body, theme.pixels("text-body"));
        assertEquals(caption, theme.pixels("text-caption"));
        assertEquals(title, theme.pixels("text-title"));
        assertEquals(action, theme.pixels("text-action"));
        assertEquals(sum, theme.pixels("text-sum"));
        assertEquals(gap, theme.pixels("gap"));
        assertEquals(margin, theme.pixels("margin"));
        assertEquals(button, theme.pixels("button"));
        assertEquals(pay, theme.pixels("pay-button"));
        assertEquals(row, theme.pixels("row"));
        assertEquals(icon, theme.pixels("icon"));
    }

    @ParameterizedTest
    @CsvSource({"3600,2000,100", "3601,2000,125", "1080,4000,100"})
    void aWideScreenStartsAfter36Fingers(int width, int height, int button) {
        assertEquals(button, theme(width, height, 100, 1).pixels("button"));
    }

    @Test
    void theTextSliderHasItsLimits() {
        assertEquals(14, theme(1920, 1080, 67, 0.01).pixels("text-body"));
        assertEquals(24, theme(1920, 1080, 67, 100).pixels("text-body"));
        assertEquals(22, theme(1920, 1080, 67, 1.1).pixels("text-body"));
    }
}
