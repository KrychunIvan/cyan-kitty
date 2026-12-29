package ua.wildwinner.cyankitty.test;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ua.wildwinner.cyankitty.swtbot.client.Locator;

import static ua.wildwinner.cyankitty.swtbot.client.SwtAssertions.assertThat;

/** Every dialog of the gallery is opened, looked at and answered. */
class DialogGalleryTest {

    private static final String FORM = "Dish: Fish & chips";

    private Locator open(GalleryApp app, String button, String title) {
        app.page.locator("SquareButton").withText(button).click();

        return app.page.shell(title).waitFor(5_000);
    }

    private Locator button(GalleryApp app, String title, String text) {
        return app.page.locator("SquareButton").inShell(title).withText(text);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1920x1080/48", "1024x768/40", "1280x800/71"})
    void aFormIsCorrectedAndSaved(String terminal) throws Exception {
        String[] parts = terminal.split("/");
        try (GalleryApp app = new GalleryApp(parts[0], Integer.parseInt(parts[1]))) {
            Locator form = open(app, "Form", FORM);
            button(app, FORM, "OK").click();
            Locator error = app.page.locator("Label").inShell(FORM).withText("The price is a number, like 130.00");
            error.waitFor(5_000);
            app.screenshot("dialog-form-" + parts[0]);
            Locator price = app.page.locator("Text").inShell(FORM).nth(1);
            price.fill("130.00");
            error.waitForHidden(5_000);
            Locator list = app.page.locator("Table");
            app.page.locator("DropDown").inShell(FORM).first().tap();
            list.first().waitFor(5_000);
            app.screenshot("dialog-list-" + parts[0]);
            list.first().openRow(0);
            list.waitForHidden(5_000);
            button(app, FORM, "OK").click();
            form.waitForHidden(5_000);
            assertThat(app.page.getByText("Pressed: saved 130.00")).isVisible();
        }
    }

    @Test
    void messagesAreAnswered() throws Exception {
        try (GalleryApp app = new GalleryApp("1920x1080", 67)) {
            String question = "Close the bill without tickets?";
            Locator dialog = open(app, "Question", question);
            app.screenshot("dialog-question");
            button(app, question, "Print and close").click();
            dialog.waitForHidden(5_000);
            assertThat(app.page.getByText("Pressed: answer 64")).isVisible();
            answer(app, "Failure", "The receipt is not printed", "OK");
            answer(app, "Deletion", "Delete the dish?", "Delete");
            answer(app, "Warning", "Attention", "Cancel");
            answer(app, "Number", "How much?", "Cancel");
            answer(app, "Actions", "More", "Close");
            answer(app, "Countdown", "Starts by itself", "Cancel");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"1920x1080/67", "1024x768/40"})
    void waitingAndRangesWork(String terminal) throws Exception {
        String[] parts = terminal.split("/");
        try (GalleryApp app = new GalleryApp(parts[0], Integer.parseInt(parts[1]))) {
            String period = "Report for a period";
            Locator dialog = open(app, "Period", period);
            app.screenshot("dialog-period-" + parts[0]);
            button(app, period, "OK").click();
            dialog.waitForHidden(5_000);
            String receipts = "Receipts by number";
            dialog = open(app, "Receipts", receipts);
            button(app, receipts, "OK").click();
            dialog.waitForHidden(5_000);
            assertThat(app.page.getByText("Pressed: receipts 1 - 1")).isVisible();
            answer(app, "Colours", "Colours of the button", "Cancel");

            app.page.locator("SquareButton").withText("Wait").click();
            app.page.getByText("The Z report is being printed").waitFor(1_000);
            app.screenshot("wait-" + parts[0]);
            app.page.getByText("Pressed: printed").waitFor(5_000);

            app.page.locator("SquareButton").withText("Next step").click();
            app.screenshot("steps-" + parts[0]);
            answer(app, "Refusal", "Error", "OK");
        }
    }

    @Test
    void aTextAndAWholeNumberAreTyped() throws Exception {
        try (GalleryApp app = new GalleryApp("1920x1080", 67)) {
            type(app, "Name", "Name of the bill", "Birthday", "Pressed: name Birthday");
            type(app, "Guests", "How many guests?", "12", "Pressed: guests 12");
        }
    }

    private void type(GalleryApp app, String button, String title, String value, String said) {
        Locator dialog = open(app, button, title);
        button(app, title, "OK").click();
        assertThat(dialog).isVisible(); // nothing is typed yet
        app.screenshot("dialog-" + button.toLowerCase());
        app.page.locator("Text").inShell(title).fill(value);
        button(app, title, "OK").click();
        dialog.waitForHidden(5_000);
        assertThat(app.page.getByText(said)).isVisible();
    }

    private void answer(GalleryApp app, String button, String title, String answer) {
        Locator dialog = open(app, button, title);
        app.screenshot("dialog-" + button.toLowerCase());
        button(app, title, answer).click();
        dialog.waitForHidden(5_000);
    }
}
