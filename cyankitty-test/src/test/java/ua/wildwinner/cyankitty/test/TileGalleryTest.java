package ua.wildwinner.cyankitty.test;

import ua.wildwinner.cyankitty.swtbot.client.Locator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static ua.wildwinner.cyankitty.swtbot.client.SwtAssertions.assertThat;

class TileGalleryTest {

    private static GalleryApp app;

    @BeforeAll
    static void start() throws Exception {
        app = new GalleryApp("1366x768", 47);
    }

    @AfterAll
    static void stop() throws Exception {
        app.close();
    }

    private Locator tile(String text) {
        return app.page.locator("Tile").withText(text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Salads", "Steak", "Baked vegetables", "Without a photo", "Price on the photo", "Whole tile"})
    void canBePressed(String name) {
        tile(name).tap();
        assertThat(app.page.getByText("Pressed: " + name)).isVisible();
    }

    @Test
    void aStoppedDishCannotBeChosen() {
        assertThat(tile("Mackerel with vegetables")).isDisabled();
    }

    @Test
    void aSuperGroupKeepsItsState() {
        assertThat(tile("Kitchen")).isChecked();
        assertThat(tile("Bar")).isNotChecked();
        tile("Bar").tap();
        assertThat(tile("Bar")).isChecked();
    }
}
