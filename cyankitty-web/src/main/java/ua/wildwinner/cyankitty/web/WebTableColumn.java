package ua.wildwinner.cyankitty.web;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import java.util.Comparator;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * A column of a {@link WebTable}. Where its value is {@code null} the row has nothing in this column: no text, no tick,
 * nothing to edit.
 */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public class WebTableColumn<T> {

    final WebTable<T> table;
    final Function<? super T, ?> value;
    /** Of a column of ticks. */
    final BiConsumer<? super T, Boolean> ticked;

    String title;
    double width;
    boolean right;
    boolean center;
    boolean secret;
    boolean visible = true;
    boolean optional;
    Comparator<? super T> order;
    Function<? super T, String> style;
    BiFunction<? super T, String, String> editor;
    Runnable titleListener;

    public WebTableColumn<T> title(String title) {
        this.title = title;
        return changed();
    }

    /** In heights of the body text; 0, as it is at first, shares what the others leave. */
    public WebTableColumn<T> width(double texts) {
        width = texts;
        return changed();
    }

    /** Numbers stand on the right. */
    public WebTableColumn<T> right() {
        right = true;
        return changed();
    }

    public WebTableColumn<T> center() {
        center = true;
        return changed();
    }

    /** Taken away and brought back by the program or the person. */
    public WebTableColumn<T> visible(boolean visible) {
        this.visible = visible;
        return changed();
    }

    /** Gives way on a narrow screen, the last one first. */
    public WebTableColumn<T> optional() {
        optional = true;
        return changed();
    }

    /** A tap on the title sorts by it, the next one backwards. Rows stay under their parents. */
    public WebTableColumn<T> sortBy(Comparator<? super T> order) {
        this.order = order;
        return changed();
    }

    /** A tap on the title is left to the program, which orders the rows itself and tells with {@link WebTable#sort}. */
    public WebTableColumn<T> onTitle(Runnable listener) {
        titleListener = listener;
        return changed();
    }

    /** {@code strong}, {@code muted}, {@code danger}, several with a space, or {@code null}. */
    public WebTableColumn<T> style(Function<? super T, String> style) {
        this.style = style;
        return changed();
    }

    /** Edited in its place. The editor stores the text and returns {@code null}, or says what is wrong with it. */
    public WebTableColumn<T> onEdit(BiFunction<? super T, String, String> editor) {
        this.editor = editor;
        return changed();
    }

    /** Typed unseen and from the beginning, for passwords. What stands in the cell is up to the value. */
    public WebTableColumn<T> secret() {
        secret = true;
        return changed();
    }

    private WebTableColumn<T> changed() {
        table.changed();
        return this;
    }
}
