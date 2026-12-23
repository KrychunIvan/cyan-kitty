package ua.wildwinner.cyankitty;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The look is set in style sheets only. An SVG is drawn on white and on black to find its transparency, that is not a look. */
class NoHardcodeTest {

    private static final Pattern LOOK = Pattern.compile("new RGB\\(\\d|new (Color|Font|FontData)\\([^)]*(\"|, \\d)"
            + "|getSystemColor|#[0-9A-Fa-f]{6}|\"Segoe"
            + "|(margin|spacing|Margin|Spacing)\\w* = [1-9]"
            + "|(pixels|insets|setLineWidth)\\([1-9]");

    @Test
    void componentsHoldNoColoursFontsOrSizes() throws IOException {
        List<String> found = new ArrayList<>();
        List<Path> sources;
        try (Stream<Path> files = Files.walk(Paths.get("src/main/java/ua/wildwinner/cyankitty"))) {
            sources = files.filter(file -> file.toString().endsWith(".java") && !file.endsWith("SvgImageDescriptor.java")).collect(Collectors.toList());
        }
        for (Path source : sources) {
            for (String line : Files.readAllLines(source, StandardCharsets.UTF_8)) {
                if (LOOK.matcher(line).find()) {
                    found.add(source.getFileName() + ": " + line.trim());
                }
            }
        }
        assertTrue(sources.size() > 3);
        assertEquals(Collections.emptyList(), found);
    }
}
