package ua.wildwinner.cyankitty.test;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.wildwinner.cyankitty.swtbot.client.Locator;

import java.time.YearMonth;

class WebGalleryTest {

    private static GalleryApp app;

    @BeforeAll
    static void start() throws Exception {
        app = new GalleryApp("1024x768", 47);
    }

    @AfterAll
    static void stop() throws Exception {
        app.close();
    }

    /** The middle of the picker is a day of the shown month. */
    @Test
    void aDayIsPickedInThePage() {
        Locator picker = app.page.locator("WebViewComposite");
        app.page.locator("SquareButton").withText("Date").click();
        picker.waitFor(5_000);
        app.page.waitUntil("a day to be picked", () -> {
            if (picker.isVisible()) {
                picker.tap(); // the page may still be loading
            }
            return app.page.locator("Label").hasText("Pressed: " + YearMonth.now()).isVisible();
        }, 20_000);
        picker.waitForHidden(5_000);
    }

    /** Its picker is still starting then, and the next one has to start all the same. */
    @Test
    void aDialogIsClosedAtOnce() {
        Locator field = app.page.locator("WebDateEntry");
        app.page.locator("SquareButton").withText("Form").click();
        field.waitFor(5_000);
        field.tap();
        app.page.locator("SquareButton").withText("Cancel").click();
        field.waitForHidden(5_000);
        aDateOfADialogIsPickedInThePage();
    }

    /** The picker over a dialog, which is modal. */
    @Test
    void aDateOfADialogIsPickedInThePage() {
        Locator field = app.page.locator("WebDateEntry");
        Locator picker = app.page.locator("WebViewComposite");
        app.page.locator("SquareButton").withText("Form").click();
        field.waitFor(5_000);
        String before = field.textContent();
        field.tap();
        picker.waitFor(5_000);
        app.page.waitUntil("a day to be picked", () -> {
            if (picker.isVisible()) {
                picker.tap();
            }
            return !field.textContent().equals(before);
        }, 20_000);
        picker.waitForHidden(5_000);
        app.page.locator("SquareButton").withText("Cancel").click();
        field.waitForHidden(5_000);
    }
}
