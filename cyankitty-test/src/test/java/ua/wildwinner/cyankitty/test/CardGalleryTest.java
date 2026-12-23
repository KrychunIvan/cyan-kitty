package ua.wildwinner.cyankitty.test;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.wildwinner.cyankitty.swtbot.client.Locator;

import static ua.wildwinner.cyankitty.swtbot.client.SwtAssertions.assertThat;

class CardGalleryTest {

    private static GalleryApp app;

    @BeforeAll
    static void start() throws Exception {
        app = new GalleryApp("1024x768", 40);
    }

    @AfterAll
    static void stop() throws Exception {
        app.close();
    }

    private Locator cards() {
        return app.page.locator("Card");
    }

    @Test
    void showItsDataAndCanBePressed() {
        assertThat(cards()).hasCount(3);
        assertThat(app.page.getByText("Main street, 12")).isVisible();
        cards().nth(0).tap();
        assertThat(app.page.getByText("Pressed: No 47")).isVisible();
    }

    @Test
    void aClosedOneCannotBePressed() {
        assertThat(cards().nth(2)).isDisabled();
    }
}
