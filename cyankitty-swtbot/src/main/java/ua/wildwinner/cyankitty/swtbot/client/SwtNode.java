package ua.wildwinner.cyankitty.swtbot.client;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/** One control of the live UI, as {@code /widgets?format=tsv} reported it. Immutable snapshot. */
public final class SwtNode {

    public final int index;
    public final int shell;
    public final int depth;
    /** Class simple names up to {@code Control}, most specific first. */
    public final List<String> types;
    public final String text;
    public final List<String> flags;
    /** Table rows (cells joined by " | "), Tree top-level items, Combo/List entries. */
    public final List<String> items;
    public final String data;

    private SwtNode(int index, int shell, int depth, List<String> types, String text, List<String> flags,
                    List<String> items, String data) {
        this.index = index;
        this.shell = shell;
        this.depth = depth;
        this.types = types;
        this.text = text;
        this.flags = flags;
        this.items = items;
        this.data = data;
    }

    static SwtNode parse(String line) {
        String[] f = line.split("\t", -1);
        if (f.length != 8) {
            throw new IllegalArgumentException("expected 8 tab-separated fields, got " + f.length + ": " + line);
        }
        return new SwtNode(Integer.parseInt(f[0]), Integer.parseInt(f[1]), Integer.parseInt(f[2]),
                split(f[3], ","), f[4], split(f[5], ","), split(f[6], "\u001F"), f[7]);
    }

    private static List<String> split(String s, String separator) {
        return s.isEmpty() ? Collections.<String>emptyList()
                : Collections.unmodifiableList(Arrays.asList(s.split(Pattern.quote(separator), -1)));
    }

    public String type() {
        return types.isEmpty() ? "?" : types.get(0);
    }

    public boolean is(String type) {
        return types.contains(type);
    }

    public boolean visible() {
        return flags.contains("visible");
    }

    public boolean enabled() {
        return flags.contains("enabled");
    }

    public boolean checked() {
        return flags.contains("on");
    }

    @Override
    public String toString() {
        return "#" + index + " " + type() + (text.isEmpty() ? "" : " \"" + text + "\"") + " " + flags
                + (data.isEmpty() ? "" : " " + data);
    }
}
