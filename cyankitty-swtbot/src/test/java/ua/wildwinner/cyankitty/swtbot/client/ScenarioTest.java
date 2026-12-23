package ua.wildwinner.cyankitty.swtbot.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioTest {

    private final SwtPage page = SwtPage.connect("http://127.0.0.1:1");

    /** Step-less files, so nothing reaches the (absent) bridge: only include resolution is exercised. */
    @Test
    void includeResolvesNextToTheFileWithParamDefaultsAndOverrides(@TempDir Path dir) throws IOException {
        Files.createDirectories(dir.resolve("auth"));
        Files.createDirectories(dir.resolve("smoke"));
        write(dir.resolve("auth/empty.scn"), "# @kind step\n");
        write(dir.resolve("auth/indirect.scn"), "# @kind step\n# @param target empty.scn\ninclude ${target}\n");
        write(dir.resolve("smoke/ok.scn"), "# @kind flow\ninclude ../auth/indirect.scn\n");
        write(dir.resolve("smoke/bad.scn"), "include ../auth/indirect.scn target=missing.scn\n");

        Scenario.Result ok = Scenario.runFile(page, dir.resolve("smoke/ok.scn"));
        assertTrue(ok.passed(), ok.report());

        Scenario.Result bad = Scenario.runFile(page, dir.resolve("smoke/bad.scn"));
        assertTrue(bad.failure().startsWith("auth/indirect.scn:3: include ${target}"), bad.failure());
        assertTrue(bad.failure().contains("(via smoke/bad.scn:1)"), bad.failure());
        assertTrue(bad.failure().contains("missing.scn"), bad.failure());
        assertTrue(bad.report().startsWith("FAILED at auth/indirect.scn:3"), bad.report());

        Scenario.Result unbound = Scenario.run(page, "click text=${nobody}", null);
        assertTrue(unbound.failure().contains("no value for ${nobody}"), unbound.failure());

        assertEquals("flow", Scenario.kind("# @kind flow\ninclude x.scn"));
    }

    private static void write(Path file, String text) throws IOException {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void tokenizesQuotesAndSplitsLocatorFromArguments() {
        List<String> tokens = Scenario.tokenize("fill Text shell=\"Вхід у систему\" first \"15 01\" ENTER");
        assertEquals(Arrays.asList("fill", "Text", "shell=Вхід у систему", "first", "15 01", "ENTER"), tokens);

        tokens.remove(0);
        Locator locator = Scenario.locator(page, tokens);
        assertEquals("locator(Text).inShell(\"Вхід у систему\").nth(0)", locator.toString());
        assertEquals(Arrays.asList("15 01", "ENTER"), tokens, "what follows the locator are the arguments");
    }

    @Test
    void loneShellFilterTargetsTheShellAndBareWordAfterFilterIsAnArgument() {
        assertEquals("locator(Shell).withText(\"Main\")",
                Scenario.locator(page, Scenario.tokenize("shell=Main")).toString());

        List<String> tokens = Scenario.tokenize("Combo nth=1 Готівка");
        assertEquals("locator(Combo).nth(1)", Scenario.locator(page, tokens).toString());
        assertEquals(Arrays.asList("Готівка"), tokens);
    }
}
