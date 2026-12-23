package ua.wildwinner.cyankitty.theme;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StyleSheetTest {

    private StyleSheet sheet(String... sources) {
        Map<String, String> given = new HashMap<>();
        given.put(StyleSheet.SCREEN_WIDTH, "1920px");
        given.put(StyleSheet.SCREEN_HEIGHT, "1080px");
        given.put("--finger", "60px");

        return new StyleSheet(given, Arrays.asList(sources));
    }

    private String rules(String... sources) {
        return sheet(sources).getRules().replaceAll("\\s+", " ").replace("{ }", "{}").trim();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "calc(1px + 2px * 3)|7px", "calc((1px + 2px) * 3)|9px", "calc(10px - 4px - 3px)|3px", "calc(-2 * 3px)|-6px",
            "calc(7px / 2)|3.5px", "calc(90px / 60px)|1.5", "min(5px, 3px, 4px)|3px", "max(5px, 3px)|5px",
            "clamp(14px, 5px, 24px)|14px", "clamp(14px, 20px, 24px)|20px", "clamp(14px, 50px, 24px)|24px",
            "round(10px, 4px)|12px", "round(9.9px, 4px)|8px", "round(20.5px, 1px)|21px",
            "max(1px, calc(2px * 2))|4px", "1px max(2px, 3px) 4px|1px 3px 4px", "#FFFFFF|#FFFFFF", "0.1px|0.1px",
            "calc(0.1px + 0.2px)|0.3px"})
    void worksOutTheArithmetic(String source, String expected) {
        assertEquals(expected, sheet().resolve(source));
    }

    @ParameterizedTest
    @ValueSource(strings = {"calc(1px + 2)", "calc(1px * 2px)", "calc(1px / 0)", "calc(1px", "max(1px, 2%)", "calc()",
            "round(5px)", "calc(1px 2px)", "var(--nobody)", "calc(1px + )"})
    void refusesNonsense(String source) {
        assertThrows(IllegalArgumentException.class, () -> sheet().resolve(source));
    }

    @Test
    void variablesReferToEachOtherInAnyOrder() {
        assertEquals("Button { width: 125px;}", rules(
                ":root { --a: calc(var(--b) * 2); --b: calc(var(--finger) + 2.5px); } Button { width: var(--a); }"));
    }

    @Test
    void theLastDefinitionWinsButNotOverTheProgram() {
        StyleSheet sheet = sheet(":root { --a: 1px; --finger: 1px; }", ":root { --a: 2px; }");
        assertEquals("2px", sheet.getVariable("--a"));
        assertEquals("60px", sheet.getVariable("--finger"));
    }

    @Test
    void aBadPropertyIsDroppedAlone() {
        assertEquals("Button { color: #111111; width: 5px;}", rules(
                "Button { color: #111111; height: var(--nobody); gap: calc(1px + 1); width: 5px; }"));
    }

    @Test
    void aVariableThatRefersToItselfIsNotFollowedForever() {
        assertEquals("Button {}", rules(":root { --a: var(--b); --b: var(--a); } Button { width: var(--a); }"));
    }

    @Test
    void commentsAndQuotesAreNotRules() {
        assertEquals("Label { font-family: 'a;b}c';}", rules("/* A { x: y } */ Label { /* ; */ font-family: 'a;b}c'; }"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "(width > 1919px)|true", "(width > 1920px)|false", "(width >= 1920px)|true", "(min-width: 1920px)|true",
            "(max-width: 1919px)|false", "(height < calc(18 * var(--finger)))|false", "(height < calc(19 * var(--finger)))|true",
            "(orientation: landscape)|true", "(orientation: portrait)|false",
            "(orientation: landscape) and (width > 100px)|true", "(orientation: landscape) and (width < 100px)|false",
            "(colour)|false", "(depth > 1px)|false"})
    void mediaQueriesLookAtTheScreen(String query, boolean matches) {
        assertEquals(matches ? "2px" : "1px",
                sheet(":root { --a: 1px; } @media " + query + " { :root { --a: 2px; } }").getVariable("--a"));
        assertEquals(matches ? "PhotoButton { width: 1px;}" : "", rules("@media " + query + " { PhotoButton { width: 1px; } }"));
    }

    @Test
    void anUnclosedRuleDoesNotTakeTheOthersWithIt() {
        assertEquals("A { x: 1;}", rules("A { x: 1; } B { y: 2;"));
    }
}
