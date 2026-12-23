package ua.wildwinner.cyankitty.theme;

import java.util.ArrayList;
import java.util.List;

/**
 * The arithmetic of CSS: calc(), min(), max(), clamp() and round(), the last one with a step: round(7px, 4px).
 */
final class Expression {

    private final String text;
    private int at;

    private Expression(String text) {
        this.text = text;
    }

    static Quantity evaluate(String text) {
        Expression expression = new Expression(text);
        Quantity result = expression.sum();
        expression.skipSpaces();
        if (expression.at < text.length()) {
            throw expression.error("unexpected end of expression");
        }

        return result;
    }

    private Quantity sum() {
        Quantity result = product();
        while (true) {
            if (take('+')) {
                result = result.plus(product());
            } else if (take('-')) {
                result = result.plus(product().times(new Quantity(-1, "")));
            } else {
                return result;
            }
        }
    }

    private Quantity product() {
        Quantity result = operand();
        while (true) {
            if (take('*')) {
                result = result.times(operand());
            } else if (take('/')) {
                result = result.divide(operand());
            } else {
                return result;
            }
        }
    }

    private Quantity operand() {
        if (take('-')) {
            return operand().times(new Quantity(-1, ""));
        }
        if (take('(')) {
            Quantity result = sum();
            expect(')');
            return result;
        }
        skipSpaces();
        if (at < text.length() && Character.isLetter(text.charAt(at))) {
            return function(word());
        }

        return number();
    }

    private Quantity number() {
        int start = at;
        while (at < text.length() && (Character.isDigit(text.charAt(at)) || text.charAt(at) == '.')) {
            at++;
        }
        if (start == at) {
            throw error("a number is expected");
        }
        double value = Double.parseDouble(text.substring(start, at));

        return new Quantity(value, word());
    }

    private String word() {
        int start = at;
        while (at < text.length() && (Character.isLetter(text.charAt(at)) || text.charAt(at) == '%')) {
            at++;
        }

        return text.substring(start, at);
    }

    private Quantity function(String name) {
        expect('(');
        List<Quantity> arguments = new ArrayList<>();
        do {
            arguments.add(sum());
        } while (take(','));
        expect(')');

        Quantity first = arguments.get(0);
        switch (name) {
            case "calc":
                requireArguments(name, arguments, 1);
                return first;
            case "min":
                return arguments.stream().reduce((a, b) -> a.compareTo(b) <= 0 ? a : b).get();
            case "max":
                return arguments.stream().reduce((a, b) -> a.compareTo(b) >= 0 ? a : b).get();
            case "clamp":
                requireArguments(name, arguments, 3);
                Quantity high = arguments.get(2);
                Quantity limited = arguments.get(1).compareTo(high) <= 0 ? arguments.get(1) : high;
                return limited.compareTo(first) >= 0 ? limited : first;
            case "round":
                requireArguments(name, arguments, 2);
                return first.round(arguments.get(1));
            default:
                throw error("unknown function " + name);
        }
    }

    private void requireArguments(String name, List<Quantity> arguments, int count) {
        if (arguments.size() != count) {
            throw error(name + " takes " + count + " argument(s)");
        }
    }

    private boolean take(char expected) {
        skipSpaces();
        if (at < text.length() && text.charAt(at) == expected) {
            at++;
            return true;
        }

        return false;
    }

    private void expect(char expected) {
        if (!take(expected)) {
            throw error("'" + expected + "' is expected");
        }
    }

    private void skipSpaces() {
        while (at < text.length() && Character.isWhitespace(text.charAt(at))) {
            at++;
        }
    }

    private IllegalArgumentException error(String message) {
        return new IllegalArgumentException(message + " at " + at + " in '" + text + "'");
    }
}
