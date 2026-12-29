package ua.wildwinner.cyankitty.test;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ua.wildwinner.cyankitty.swtbot.client.Locator;

class WebTableGalleryTest {

    /** The second time in a page that has been in the first window. */
    @ParameterizedTest
    @CsvSource({"1024x768, 40", "1920x1080, 67"})
    void aRowIsChosenInEveryTable(String screen, int finger) throws Exception {
        try (GalleryApp app = new GalleryApp(screen, finger)) {
            for (int i = 0; i < 2; i++) {
                app.page.locator("SquareButton").withText("Normal").click();
                app.page.locator("SquareButton").withText("Table").click();
                Locator table = app.page.locator("WebTable");
                Locator inside = app.page.locator("WebViewComposite");
                table.waitFor(5_000);
                app.page.waitUntil("a dish to be chosen", () -> {
                    inside.tap(); // the engine may still be starting
                    return app.page.locator("Label").hasText("Pressed: Salads, dish").isVisible();
                }, 20_000);
                app.page.locator("SquareButton").withText("Close the menu").click();
                table.waitForHidden(5_000);
            }
        }
    }

    @ParameterizedTest
    @CsvSource({"1024x768, 40", "1920x1080, 67"})
    void aLineOfABillIsChosen(String screen, int finger) throws Exception {
        try (GalleryApp app = new GalleryApp(screen, finger)) {
            app.page.locator("SquareButton").withText("Viewer").click();
            Locator inside = app.page.locator("WebViewComposite");
            inside.waitFor(5_000);
            app.page.waitUntil("a line to be chosen", () -> {
                inside.tap(); // the engine may still be starting
                return app.page.locator("Label").hasText("Pressed: Steak").isVisible();
            }, 20_000);
        }
    }
}
