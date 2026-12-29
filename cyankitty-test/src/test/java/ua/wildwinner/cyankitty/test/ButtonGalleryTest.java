package ua.wildwinner.cyankitty.test;

import ua.wildwinner.cyankitty.swtbot.client.Locator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Files;
import java.nio.file.Paths;

import static ua.wildwinner.cyankitty.swtbot.client.SwtAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ButtonGalleryTest {

    private static GalleryApp app;

    @BeforeAll
    static void start() throws Exception {
        app = new GalleryApp("1920x1080", 67);
    }

    @AfterAll
    static void stop() throws Exception {
        app.close();
    }

    private Locator button(String text) {
        return app.page.locator("SquareButton").withText(text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Primary", "Normal", "On card", "Delete", "Irreversible", "Chosen"})
    void everyStyleCanBePressedAndSwitchedOff(String name) {
        button(name).tap();
        assertThat(app.page.getByText("Pressed: " + name)).isVisible();
        assertThat(button(name)).isEnabled();
        assertThat(button(name + " off")).isDisabled();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Left", "Right", "Top", "Bottom", "Print and close the bill", "stretch", "Pill", "Own style"})
    void everyVariantCanBePressed(String name) {
        button(name).tap();
        assertThat(app.page.getByText("Pressed: " + name)).isVisible();
    }

    @Test
    void theToggleKeepsItsState() {
        button("Toggle").tap();
        assertThat(button("Toggle")).isChecked();
        button("Toggle").tap();
        assertThat(button("Toggle")).isNotChecked();
    }

    @Test
    void anSvgButtonIsPressed() {
        button("Add").tap();
        assertThat(app.page.getByText("Pressed: Add")).isVisible();
        assertThat(button("Add off")).isDisabled();
    }

    @Test
    void tilesAreTurnedOver() {
        Locator last = app.page.locator("PhotoButton").withText("Dish 14");
        assertThat(last).isHidden();
        button("Next page").tap();
        assertThat(last).isVisible();
        last.tap();
        assertThat(app.page.getByText("Pressed: Dish 14")).isVisible();
        button("Previous page").tap();
        assertThat(last).isHidden();
    }

    @Test
    void theKeyboardPressesToo() {
        button("Delete").tap();
        button("Normal").press("ENTER");
        assertThat(app.page.getByText("Pressed: Normal")).isVisible();
    }

    @ParameterizedTest
    @ValueSource(strings = {"1280x800/71", "1024x768/40", "2560x1440/51"})
    void opensOnOtherTerminals(String terminal) throws Exception {
        String[] parts = terminal.split("/");
        try (GalleryApp other = new GalleryApp(parts[0], Integer.parseInt(parts[1]))) {
            assertThat(other.page.locator("SquareButton")).hasCount(32 + 13 + 3 + 3 + 8 + 2 + 8 + 9 + 3);
            String name = "buttons-" + parts[0] + "-" + parts[1];
            other.screenshot(name);
            assertTrue(Files.size(Paths.get("build", "gallery", name + ".png")) > 0);
        }
    }
}
