package ua.wildwinner.cyankitty.test;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ua.wildwinner.cyankitty.swtbot.client.SwtNode;
import ua.wildwinner.cyankitty.swtbot.client.Locator;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.net.URLEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

    /** The gallery colours its labels as the page, those of a card stand on the card. */
    @Test
    void itsTextsHaveNoBackgroundOfTheirOwn() throws Exception {
        SwtNode address = app.page.getByText("Main street, 12").all().get(0);
        File file = new File("build/gallery/card-text.png").getAbsoluteFile();
        cards().nth(0).scrollIntoView();
        try (InputStream answer = new URL(app.page.url() + "/screenshot?crop=" + address.index + "&path="
                + URLEncoder.encode(file.getPath(), "UTF-8")).openStream()) {
            answer.read();
        }
        BufferedImage picture = ImageIO.read(file);
        assertEquals("ffffffff", Integer.toHexString(picture.getRGB(9, 9)), "the corner of the label, the picture has 8 pixels around it");
    }

    @Test
    void aClosedOneCannotBePressed() {
        assertThat(cards().nth(2)).isDisabled();
    }
}
