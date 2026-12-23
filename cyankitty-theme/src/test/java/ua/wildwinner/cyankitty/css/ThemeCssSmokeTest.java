package ua.wildwinner.cyankitty.css;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Display;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;

class ThemeCssSmokeTest {

    private static final String CSS =
            "#color-mainButton-active-bg1 { color: #2F3661; }\n" +
            "#MenuViewerFont { font-family: 'Segoe UI'; font-size: 12px; font-weight: normal; }\n" +
            "#comma-family { font-family: 'Segoe UI', sans-serif; font-size: 8pt; font-weight: bold; font-style: italic; }\n";

    private static Display display;
    private static ThemeCss themeCss;
    private static ThemeCss emptyThemeCss;

    @BeforeAll
    static void setUp() {
        display = new Display();
        themeCss = new ThemeCss(display, CSS);
        emptyThemeCss = new ThemeCss(display, "");
    }

    @AfterAll
    static void tearDown() {
        display.dispose();
    }

    @Test
    void sanitizeReplacesInvalidChars() {
        Assertions.assertEquals("color-mainButton-active-bg1", ThemeCss.sanitize("color.mainButton.active.bg1"));
    }

    @Test
    void resolvesColorFromMatchingRule() {
        Optional<RGB> rgb = themeCss.resolveColor("color.mainButton.active.bg1");
        Assertions.assertTrue(rgb.isPresent(), "expected a resolved color");
        Assertions.assertEquals(new RGB(0x2F, 0x36, 0x61), rgb.get());
    }

    @Test
    void returnsEmptyWhenNoRuleMatches() {
        Optional<RGB> rgb = themeCss.resolveColor("totally.unknown.name");
        Assertions.assertFalse(rgb.isPresent(), "expected no resolved color");
    }

    @Test
    void returnsEmptyWhenCssIsEmpty() {
        Assertions.assertFalse(emptyThemeCss.resolveColor("color.mainButton.active.bg1").isPresent());
        Assertions.assertFalse(emptyThemeCss.resolveFont("MenuViewerFont").isPresent());
    }

    @Test
    void resolvesFontFromMatchingRule() {
        Optional<FontData> fontData = themeCss.resolveFont("MenuViewerFont");
        Assertions.assertTrue(fontData.isPresent(), "expected a resolved font");
        FontData fd = fontData.get();
        Assertions.assertEquals("Segoe UI", fd.getName());
        Assertions.assertEquals(12 * 72f / display.getDPI().y, fd.height, "12px are pixels, not points");
        Assertions.assertEquals(SWT.NORMAL, fd.getStyle());
    }

    @Test
    void resolvesFontWithCommaFamilyAndBoldItalic() {
        Optional<FontData> fontData = themeCss.resolveFont("comma-family");
        Assertions.assertTrue(fontData.isPresent(), "expected a resolved font");
        FontData fd = fontData.get();
        Assertions.assertEquals("Segoe UI", fd.getName());
        Assertions.assertEquals(SWT.BOLD | SWT.ITALIC, fd.getStyle());
    }

    @Test
    void returnsEmptyFontWhenNoRuleMatches() {
        Assertions.assertFalse(themeCss.resolveFont("totally.unknown.name").isPresent());
    }

    @Test
    void theLastRuleWins() {
        ThemeCss twice = new ThemeCss(display, "#a { color: #111111; } #a { color: #222222; }");
        Assertions.assertEquals(new RGB(0x22, 0x22, 0x22), twice.resolveColor("a").get());
    }
}
