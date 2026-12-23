package ua.wildwinner.cyankitty.photobutton;

import org.eclipse.swt.graphics.GC;

import java.util.*;

/**
 * A text broken into lines: at its own line breaks always, between words and after hyphens when asked.
 * What does not fit ends in an ellipsis. Measured in the mode the GC is in, so draw in the same one.
 */
final class TextLines {

    final List<String> lines = new ArrayList<>();
    final int lineHeight;
    final int width;
    final int height;
    /** Nothing had to be cut. */
    final boolean whole;

    private final GC gc;
    private final int room;
    private final int firstRoom;

    /**
     * @param firstRoom width of the first line, which may have a neighbour
     * @param roomHeight at least one line is kept whatever it is
     */
    TextLines(GC gc, String text, boolean wrap, int room, int firstRoom, int roomHeight) {
        this.gc = gc;
        this.room = room;
        this.firstRoom = firstRoom;
        lineHeight = gc.getFontMetrics().getHeight();
        if (!text.isEmpty()) {
            breakLines(text, wrap);
        }
        whole = cut(Math.max(1, roomHeight / lineHeight));
        int widest = 0;
        for (String line : lines) {
            widest = Math.max(widest, gc.stringExtent(line).x);
        }
        width = widest;
        height = lineHeight * lines.size();
    }

    /** Greedy; a word is never split. */
    private void breakLines(String text, boolean wrap) {
        for (String paragraph : text.split("\\R")) {
            String line = "";
            for (String piece : wrap ? paragraph.split("(?<=[ -])") : new String[]{paragraph}) {
                if (line.isEmpty() || fits((line + piece).trim(), lines.size())) {
                    line += piece;
                } else {
                    lines.add(line.trim());
                    line = piece;
                }
            }
            lines.add(line.trim());
        }
    }

    private boolean cut(int count) {
        boolean whole = lines.size() <= count;
        while (lines.size() > count) {
            String last = lines.remove(lines.size() - 1);
            lines.set(lines.size() - 1, lines.get(lines.size() - 1) + " " + last);
        }
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            String cut = line;
            for (int end = line.length() - 1; end > 0 && !fits(cut, i); end--) {
                cut = line.substring(0, end).trim() + "\u2026";
            }
            whole &= cut.equals(line);
            lines.set(i, cut);
        }
        return whole;
    }

    private boolean fits(String line, int index) {
        return gc.stringExtent(line).x <= (index == 0 ? firstRoom : room);
    }
}
