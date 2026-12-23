package ua.wildwinner.cyankitty.swtbot.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static ua.wildwinner.cyankitty.swtbot.client.SwtAssertions.assertThat;

/**
 * A UI scenario as plain text, one step per line - what {@code POST /run} on the bridge and the
 * {@code :cyankitty-test:test} scenario files execute. Steps are the {@link Locator} actions and
 * {@link SwtAssertions}: each looks once, and only {@code wait} waits:
 * <pre>
 *   # login
 *   fill Text shell="Вхід" first 1234
 *   click BaseSquareButton text="OK"
 *   wait visible shell="Main" 10000
 *   expect active shell="Main"
 *   expect count Table 1
 *   key F9 CTRL+ALT
 * </pre>
 * A step is {@code command [locator...] [args...]}. Locator tokens: a leading bare word is the type
 * (class or superclass simple name); {@code text=}, {@code has=} (contains), {@code data=},
 * {@code shell=}, {@code nth=}, {@code first}, {@code last}; bare {@code shell=X} alone targets that
 * shell. Values with spaces go in double quotes.
 *
 * <p>Commands: {@code click nativeClick tap menu scroll}, {@code fill V}, {@code press KEY},
 * {@code select OPTION}, {@code selectRow N}, {@code openRow N}, {@code key KEY [MASK]},
 * {@code activate TITLE}, {@code screenshot PATH}, {@code msgbox BUTTON} (native MessageBox), {@code wait visible|hidden LOCATOR MS}, {@code wait idle QUIET_MS TIMEOUT_MS}, and
 * {@code expect visible|hidden|enabled|disabled|checked|unchecked|active|text V|contains V|count N|items N|item V}.
 *
 * <p>Reuse: {@code include ../auth/login.scn password=1234} runs another scenario file inline
 * (path relative to the including file); inside it {@code ${password}} is that argument, defaulted by a {@code # @param password 1234}
 * header. {@code # @kind flow} marks a self-contained scenario ({@code :cyankitty-test:test} runs those),
 * {@code # @kind step} a fragment meant to be included.
 */
public final class Scenario {

    private Scenario() {
    }

    private static final Pattern VARIABLE = Pattern.compile("\\$\\{([\\w.-]+)}");
    private static final int MAX_INCLUDE_DEPTH = 10;

    /**
     * Runs every step, stopping at the first failure. Relative {@code include}s resolve against
     * {@code dir}; null allows only absolute ones.
     */
    public static Result run(SwtPage page, String script, Path dir) {
        Result result = new Result();
        exec(page, "script", script, dir, new HashMap<>(), result, new ArrayList<>());
        return result;
    }

    /** Runs a scenario file with its default parameters; its {@code include}s resolve next to it. */
    public static Result runFile(SwtPage page, Path file) {
        Result result = new Result();
        try {
            exec(page, label(file), read(file), file.toAbsolutePath().getParent(), new HashMap<>(), result, new ArrayList<>());
        } catch (RuntimeException e) {
            result.fail(file + ": " + e.getMessage());
        }
        return result;
    }

    /** {@code # @kind flow} / {@code step} header of a scenario, or null. */
    public static String kind(String script) {
        for (String line : script.split("\r?\n")) {
            if (line.trim().startsWith("# @kind ")) {
                return line.trim().substring("# @kind ".length()).trim();
            }
        }
        return null;
    }

    /**
     * {@code name} prefixes report lines ({@code auth/login.scn:4}); {@code args} are the caller's
     * {@code key=value} include arguments, over the script's {@code # @param key default} defaults;
     * {@code via} the include lines that led here, outermost first. Returns false after the failing step.
     */
    private static boolean exec(SwtPage page, String name, String script, Path dir, Map<String, String> args,
                                Result result, List<String> via) {
        String[] lines = script.split("\r?\n");
        Map<String, String> vars = new HashMap<>();
        for (String line : lines) {
            if (line.trim().startsWith("# @param ")) {
                List<String> param = tokenize(line.trim().substring("# @param ".length()));
                if (!param.isEmpty()) {
                    vars.put(param.get(0), param.size() > 1 ? param.get(1) : null);
                }
            }
        }
        vars.putAll(args);
        String indent = String.join("", Collections.nCopies(via.size(), "  "));
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            String at = name + ":" + (i + 1);
            String where = at + ": " + line;
            long started = System.nanoTime();
            try {
                List<String> tokens = tokenize(substitute(line, vars));
                if (tokens.get(0).equals("include")) {
                    if (via.size() == MAX_INCLUDE_DEPTH) {
                        throw new IllegalStateException("includes nested deeper than " + MAX_INCLUDE_DEPTH);
                    }
                    Path file = dir == null ? Paths.get(arg(tokens, 1)) : dir.resolve(arg(tokens, 1));
                    if (!file.isAbsolute()) {
                        throw new IllegalArgumentException("relative include without a scenario file to resolve it from: " + file);
                    }
                    file = file.normalize();
                    Map<String, String> includeArgs = new HashMap<>();
                    for (String t : tokens.subList(2, tokens.size())) {
                        int eq = t.indexOf('=');
                        if (eq <= 0) {
                            throw new IllegalArgumentException("include arguments are key=value, not: " + t);
                        }
                        includeArgs.put(t.substring(0, eq), t.substring(eq + 1));
                    }
                    result.log("--   " + indent + where);
                    List<String> deeper = new ArrayList<>(via);
                    deeper.add(at);
                    if (!exec(page, label(file), read(file), file.getParent(), includeArgs, result, deeper)) {
                        return false;
                    }
                    continue;
                }
                step(page, tokens);
                result.log("ok   " + ms(started) + "  " + indent + where);
            } catch (RuntimeException | AssertionError e) {
                result.log("FAIL " + ms(started) + "  " + indent + where);
                result.fail(where + (via.isEmpty() ? "" : "  (via " + String.join(" > ", via) + ")")
                        + "\n     " + e.getMessage());
                return false;
            }
        }
        return true;
    }

    private static String substitute(String line, Map<String, String> vars) {
        Matcher m = VARIABLE.matcher(line);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String value = vars.get(m.group(1));
            if (value == null) {
                throw new IllegalArgumentException("no value for ${" + m.group(1) + "}");
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        return m.appendTail(sb).toString();
    }

    private static String read(Path file) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalArgumentException("cannot read scenario " + file + ": " + e);
        }
    }

    /** {@code auth/login.scn} - folder and name, enough to find a step in the report. */
    private static String label(Path file) {
        Path parent = file.toAbsolutePath().getParent();
        return (parent == null || parent.getFileName() == null ? "" : parent.getFileName() + "/") + file.getFileName();
    }

    private static void step(SwtPage page, List<String> tokens) {
        String command = tokens.remove(0);
        switch (command) {
            case "key":
                page.press(arg(tokens, 0), tokens.size() > 1 ? tokens.get(1) : null);
                return;
            case "activate":
                page.activateShell(arg(tokens, 0));
                return;
            case "screenshot":
                page.screenshot(Paths.get(arg(tokens, 0)));
                return;
            case "msgbox":
                page.answerMessageBox(arg(tokens, 0));
                return;
            default:
                break;
        }
        if (command.equals("wait") && "idle".equals(arg(tokens, 0))) {
            page.waitForIdle(Long.parseLong(arg(tokens, 1)), Long.parseLong(arg(tokens, 2)));
            return;
        }
        String check = command.equals("expect") || command.equals("wait") ? arg(tokens, 0) : null;
        if (check != null) {
            tokens.remove(0);
        }
        Locator locator = locator(page, tokens);
        if (command.equals("wait")) {
            long timeoutMs = Long.parseLong(arg(tokens, 0));
            if (check.equals("visible")) {
                locator.waitFor(timeoutMs);
            } else if (check.equals("hidden")) {
                locator.waitForHidden(timeoutMs);
            } else {
                throw new IllegalArgumentException("wait visible|hidden <locator> <ms>, not: " + check);
            }
            return;
        }
        if (check != null) {
            expect(locator, check, tokens);
            return;
        }
        switch (command) {
            case "click":
                locator.click();
                break;
            case "nativeClick":
                locator.nativeClick();
                break;
            case "tap":
                locator.tap();
                break;
            case "menu":
                locator.menu();
                break;
            case "scroll":
                locator.scrollIntoView();
                break;
            case "fill":
                locator.fill(arg(tokens, 0));
                break;
            case "press":
                locator.press(arg(tokens, 0));
                break;
            case "select":
                locator.selectOption(arg(tokens, 0));
                break;
            case "selectRow":
                locator.selectRow(Integer.parseInt(arg(tokens, 0)));
                break;
            case "openRow":
                locator.openRow(Integer.parseInt(arg(tokens, 0)));
                break;
            default:
                throw new IllegalArgumentException("unknown command: " + command);
        }
    }

    private static void expect(Locator locator, String check, List<String> args) {
        SwtAssertions.LocatorAssertions that = assertThat(locator);
        switch (check) {
            case "visible":
                that.isVisible();
                break;
            case "hidden":
                that.isHidden();
                break;
            case "enabled":
                that.isEnabled();
                break;
            case "disabled":
                that.isDisabled();
                break;
            case "checked":
                that.isChecked();
                break;
            case "unchecked":
                that.isNotChecked();
                break;
            case "active":
                that.isActive();
                break;
            case "text":
                that.hasText(arg(args, 0));
                break;
            case "contains":
                that.containsText(arg(args, 0));
                break;
            case "count":
                that.hasCount(Integer.parseInt(arg(args, 0)));
                break;
            case "items":
                that.hasItemCount(Integer.parseInt(arg(args, 0)));
                break;
            case "item":
                that.containsItem(arg(args, 0));
                break;
            default:
                throw new IllegalArgumentException("unknown expectation: " + check);
        }
    }

    /** Consumes the locator tokens from the front of {@code tokens}; what is left are the arguments. */
    static Locator locator(SwtPage page, List<String> tokens) {
        Locator locator = new Locator(page);
        String shell = null;
        boolean narrowed = false; // anything besides shell=
        while (!tokens.isEmpty()) {
            String t = tokens.get(0);
            int eq = t.indexOf('=');
            String key = eq > 0 ? t.substring(0, eq) : null;
            String value = eq > 0 ? t.substring(eq + 1) : null;
            if ("shell".equals(key)) {
                shell = value;
                locator = locator.inShell(value);
            } else if ("text".equals(key)) {
                locator = locator.withText(value);
            } else if ("has".equals(key)) {
                locator = locator.hasText(value);
            } else if ("data".equals(key)) {
                locator = locator.hasData(value);
            } else if ("nth".equals(key)) {
                locator = locator.nth(Integer.parseInt(value));
            } else if (t.equals("first")) {
                locator = locator.first();
            } else if (t.equals("last")) {
                locator = locator.last();
            } else if (!narrowed && shell == null && key == null && Character.isUpperCase(t.charAt(0))) {
                locator = locator.ofType(t);
            } else {
                break;
            }
            narrowed |= !"shell".equals(key);
            tokens.remove(0);
        }
        // "expect active shell=Main": a lone shell filter means the shell itself
        return shell != null && !narrowed ? page.shell(shell) : locator;
    }

    /** Whitespace-separated, double quotes group ({@code text="Нове замовлення"}), {@code \"} escapes a quote. */
    static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        boolean any = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                current.append('"');
                i++;
            } else if (c == '"') {
                quoted = !quoted;
                any = true;
            } else if (Character.isWhitespace(c) && !quoted) {
                if (any || current.length() > 0) {
                    tokens.add(current.toString());
                }
                current.setLength(0);
                any = false;
            } else {
                current.append(c);
            }
        }
        if (quoted) {
            throw new IllegalArgumentException("unclosed quote");
        }
        if (any || current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    private static String arg(List<String> args, int index) {
        if (args.size() <= index) {
            throw new IllegalArgumentException("missing argument");
        }
        return args.get(index);
    }

    private static String ms(long startedNanos) {
        return String.format("%6dms", TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos));
    }

    public static final class Result {

        private final StringBuilder report = new StringBuilder();
        private String failure;

        private void log(String line) {
            report.append(line).append('\n');
        }

        private void fail(String why) {
            failure = why;
        }

        public boolean passed() {
            return failure == null;
        }

        /** The failing step and why, or null. */
        public String failure() {
            return failure;
        }

        /** One line per executed step: status, duration, line number, step. */
        public String report() {
            return passed() ? report + "PASSED\n" : "FAILED at " + failure + "\n\n" + report;
        }
    }
}
