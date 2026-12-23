package ua.wildwinner.cyankitty.theme;

import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Style sheets written in today's CSS, turned into what the Eclipse engine understands. The engine is of the
 * CSS2 time: it silently drops var(), calc() and @media together with the property. Here they are worked out.
 * <p>
 * Variables live in :root, the last definition wins. The ones given by the program win over any sheet.
 */
@Slf4j
public final class StyleSheet {

    public static final String SCREEN_WIDTH = "--screen-width";
    public static final String SCREEN_HEIGHT = "--screen-height";

    private static final Pattern COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern VARIABLE = Pattern.compile("var\\(\\s*(--[\\w-]+)\\s*\\)");
    private static final Pattern FUNCTION = Pattern.compile("(?<![\\w-])(calc|min|max|clamp|round)\\(");
    private static final Pattern FEATURE = Pattern.compile("\\(\\s*([\\w-]+)\\s*(<=|>=|<|>|:)\\s*(.+)\\)", Pattern.DOTALL);

    private final Map<String, String> given;
    private final Map<String, String> variables = new HashMap<>();
    private final Map<String, String> resolved = new HashMap<>();
    private final StringBuilder rules = new StringBuilder();

    public StyleSheet(Map<String, String> given, List<String> sources) {
        this.given = given;
        variables.putAll(given);

        List<String[]> blocks = new ArrayList<>();
        sources.forEach(source -> collect(COMMENT.matcher(source).replaceAll(""), blocks));
        blocks.forEach(block -> rules.append(block[0])
                .append(" {").append(resolveDeclarations(block[0], block[1])).append("}\n"));
    }

    /** The rules without a single variable or function. */
    public String getRules() {
        return rules.toString();
    }

    public Set<String> getVariables() {
        return Collections.unmodifiableSet(variables.keySet());
    }

    public String getVariable(String name) {
        String value = resolved.get(name);
        if (value == null) {
            value = resolveVariable(name, new ArrayDeque<>());
            resolved.put(name, value);
        }

        return value;
    }

    /** A value or a list of declarations with everything worked out. */
    public String resolve(String text) {
        return resolve(text, new ArrayDeque<>());
    }

    private void collect(String css, List<String[]> blocks) {
        int at = 0;
        while (true) {
            int open = find(css, '{', at);
            if (open < 0) {
                if (!css.substring(at).trim().isEmpty()) {
                    log.warn("Style sheet ends with garbage: {}", css.substring(at).trim());
                }
                return;
            }
            int close = closing(css, open, '{', '}');
            if (close < 0) {
                log.warn("Rule is never closed: {}", css.substring(at, open).trim());
                return;
            }
            String selector = css.substring(at, open).trim();
            String body = css.substring(open + 1, close);
            at = close + 1;

            if (selector.startsWith("@media")) {
                if (matches(selector.substring("@media".length()).trim())) {
                    collect(body, blocks);
                }
            } else if (selector.equals(":root")) {
                define(body);
            } else {
                blocks.add(new String[]{selector, body});
            }
        }
    }

    private void define(String body) {
        for (String declaration : split(body, ';')) {
            int colon = declaration.indexOf(':');
            String name = colon < 0 ? declaration : declaration.substring(0, colon).trim();
            if (colon < 0 || !name.startsWith("--")) {
                log.warn("Only variables belong to :root, ignored: {}", declaration);
            } else if (!given.containsKey(name)) {
                variables.put(name, declaration.substring(colon + 1).trim());
                resolved.clear();
            }
        }
    }

    private String resolveDeclarations(String selector, String body) {
        StringBuilder result = new StringBuilder();
        for (String declaration : split(body, ';')) {
            try {
                result.append(' ').append(resolve(declaration)).append(';');
            } catch (IllegalArgumentException e) {
                log.warn("Property is dropped. {} {{}}: {}", selector, declaration, e.getMessage());
            }
        }

        return result.toString();
    }

    private String resolveVariable(String name, Deque<String> path) {
        String value = variables.get(name);
        if (value == null) {
            throw new IllegalArgumentException("no variable " + name);
        }
        if (path.contains(name)) {
            throw new IllegalArgumentException("variable " + name + " refers to itself");
        }
        path.push(name);
        String result = resolve(value, path);
        path.pop();

        return result;
    }

    private String resolve(String text, Deque<String> path) {
        Matcher matcher = VARIABLE.matcher(text);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, Matcher.quoteReplacement(resolveVariable(matcher.group(1), path)));
        }
        matcher.appendTail(buffer);

        return evaluate(buffer.toString());
    }

    private String evaluate(String text) {
        StringBuilder result = new StringBuilder();
        Matcher matcher = FUNCTION.matcher(text);
        int at = 0;
        while (matcher.find(at)) {
            int close = closing(text, matcher.end() - 1, '(', ')');
            if (close < 0) {
                throw new IllegalArgumentException("')' is missing in '" + text + "'");
            }
            result.append(text, at, matcher.start())
                    .append(Expression.evaluate(text.substring(matcher.start(), close + 1)));
            at = close + 1;
        }

        return result.append(text.substring(at)).toString();
    }

    private boolean matches(String query) {
        try {
            for (String condition : query.split("\\s+and\\s+")) {
                if (!matchesFeature(condition.trim())) {
                    return false;
                }
            }
            return true;
        } catch (IllegalArgumentException e) {
            log.warn("@media {} is skipped: {}", query, e.getMessage());
            return false;
        }
    }

    private boolean matchesFeature(String condition) {
        Matcher matcher = FEATURE.matcher(condition);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("unknown condition " + condition);
        }
        String feature = matcher.group(1);
        String operator = matcher.group(2);
        String value = resolve(matcher.group(3).trim());
        Quantity width = Expression.evaluate(getVariable(SCREEN_WIDTH));
        Quantity height = Expression.evaluate(getVariable(SCREEN_HEIGHT));

        if (feature.equals("orientation")) {
            return value.equals(height.compareTo(width) > 0 ? "portrait" : "landscape");
        }
        if (operator.equals(":")) {
            operator = feature.startsWith("min-") ? ">=" : feature.startsWith("max-") ? "<=" : "=";
            feature = feature.replaceFirst("^(min|max)-", "");
        }
        if (!feature.equals("width") && !feature.equals("height")) {
            throw new IllegalArgumentException("unknown feature " + feature);
        }
        int comparison = (feature.equals("width") ? width : height).compareTo(Expression.evaluate(value));
        switch (operator) {
            case "<":
                return comparison < 0;
            case ">":
                return comparison > 0;
            case "<=":
                return comparison <= 0;
            case ">=":
                return comparison >= 0;
            default:
                return comparison == 0;
        }
    }

    private List<String> split(String text, char separator) {
        List<String> parts = new ArrayList<>();
        int at = 0;
        while (at <= text.length()) {
            int end = find(text, separator, at);
            if (end < 0) {
                end = text.length();
            }
            String part = text.substring(at, end).trim();
            if (!part.isEmpty()) {
                parts.add(part);
            }
            at = end + 1;
        }

        return parts;
    }

    /** Skips what is in quotes. */
    private int find(String text, char wanted, int from) {
        char quote = 0;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                quote = c == quote ? 0 : quote;
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == wanted) {
                return i;
            }
        }

        return -1;
    }

    private int closing(String text, int open, char opening, char closing) {
        int depth = 1;
        int at = open + 1;
        while (depth > 0) {
            int close = find(text, closing, at);
            if (close < 0) {
                return -1;
            }
            int nested = find(text, opening, at);
            boolean deeper = nested >= 0 && nested < close;
            depth += deeper ? 1 : -1;
            at = (deeper ? nested : close) + 1;
        }

        return at - 1;
    }
}
