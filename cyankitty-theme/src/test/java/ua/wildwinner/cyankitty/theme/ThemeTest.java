package ua.wildwinner.cyankitty.theme;

import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Display;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/** The external theme overrides a complete default one, so its gaps make no holes and its breakage costs only itself. */
class ThemeTest {

    private static final RGB ACCENT = new RGB(0x00, 0x67, 0xC0);

    private static Display display;

    @BeforeAll
    static void open() {
        display = new Display();
    }

    @AfterAll
    static void close() {
        display.dispose();
    }

    private Theme theme(String external) {
        return Theme.builder(display).screen(1920, 1080).finger(67).external(external).build();
    }

    @Test
    void anExternalRuleWinsOverTheDefaultOne() {
        assertEquals(new RGB(0xFF, 0, 0), theme("#color-accent { color: #FF0000; }").color("color.accent").get());
        assertEquals(new RGB(0xFF, 0, 0), theme(":root { --color-accent: #FF0000; }").color("color.accent").get());
    }

    @Test
    void whatIsMissingOutsideComesFromTheDefaults() {
        assertEquals(new RGB(0x1B, 0x1B, 0x1B), theme("#color-accent { color: #FF0000; }").color("color.text").get());
    }

    @Test
    void aBrokenValueCostsOnlyItsKey() {
        Theme theme = theme(":root { --color-accent: nonsense(1); --color-text: #112233; --gap: wide; --radius: 3px; }");
        assertEquals(ACCENT, theme.color("color.accent").get());
        assertEquals("#0067C0", theme.token("color-accent").get());
        assertEquals(new RGB(0x11, 0x22, 0x33), theme.color("color.text").get());
        assertEquals(12, theme.pixels("gap"));
        assertEquals(3, theme.pixels("radius"));
    }

    @Test
    void aBrokenRuleOrFileFallsBackToTheDefaults() {
        assertEquals(ACCENT, theme("#color-accent { color: nonsense(1); }").color("color.accent").get());
        assertEquals(ACCENT, theme("}}} rubbish {").color("color.accent").get());
    }

    @Test
    void theFileOfTheInstallationIsOptional(@TempDir Path conf) throws IOException {
        Path file = conf.resolve("theme.css");
        assertEquals(ACCENT, Theme.builder(display).external(file).build().color("color.accent").get());
        Files.write(file, "#color-accent { color: #00FF00; }".getBytes(StandardCharsets.UTF_8));
        assertEquals(new RGB(0, 0xFF, 0), Theme.builder(display).external(file).build().color("color.accent").get());
    }

    @Test
    void tokensAreReadyForCss() {
        Theme theme = theme("#font-size-old { font-family: 'Arial'; font-size: 14px; } #font-old { font-family: 'Arial'; }");
        assertEquals("20px", theme.token("text.body").get());
        assertEquals("14px", theme.token("font-size-old").get());
        assertEquals("'Arial'", theme.token("font-old").get());
        assertEquals("'Segoe UI'", theme.token("font").get());
        assertFalse(theme.token("color-doesNotExist").isPresent());
        assertThrows(IllegalArgumentException.class, () -> theme.pixels("nobody"));
    }

    @Test
    void aFontRuleMayUseVariables() {
        FontData font = theme("#font-input { font-family: var(--font); font-size: var(--text-body); }").font("font.input").get();
        assertEquals("Segoe UI", font.getName());
        assertEquals(20 * 72f / display.getDPI().y, font.height);
    }

    /** A missed key loses its property without a sound, so it is caught here. */
    @Test
    void everyVariableOfTheLibrarySheetHasAValue() throws IOException {
        String sheet = Theme.read(Theme.class.getResource("components.css"));
        Matcher matcher = Pattern.compile("var\\(--([\\w-]+)\\)").matcher(sheet);
        Theme theme = theme("");
        int found = 0;
        while (matcher.find()) {
            assertTrue(theme.token(matcher.group(1)).isPresent(), matcher.group(1));
            found++;
        }
        assertTrue(found > 20);
        assertFalse(theme.substitute(sheet).contains("var("));
    }

    /** A page knows no finger and none of our functions. */
    @Test
    void aPageGetsCountedValues() {
        String css = theme(":root { --color-accent: #123456; }").toCss();
        assertTrue(css.contains("--color-accent: #123456;"), css);
        assertTrue(css.contains("--text-body: 20px;"), css);
        assertTrue(css.contains("--font: 'Segoe UI';"), css);
        assertFalse(Pattern.compile("var\\(|calc\\(|round\\(|clamp\\(|max\\(|min\\(").matcher(css).find(), css);
    }
}
