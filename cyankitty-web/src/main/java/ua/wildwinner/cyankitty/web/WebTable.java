package ua.wildwinner.cyankitty.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.RequiredArgsConstructor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * A table, or a tree in columns, drawn by a page.
 *
 * <pre>
 *   WebTable&lt;Dish&gt; table = new WebTable&lt;&gt;(parent);
 *   table.addColumn("Name", Dish::getName).sortBy(Comparator.comparing(Dish::getName));
 *   table.addColumn("Price", Dish::getPrice).width(6).right().onEdit((dish, text) -&gt; save(dish, text));
 *   table.addCheckColumn("Stop", Dish::isStopped, Dish::setStopped).width(4);
 *   table.setChildren(Dish::getDishes);
 *   table.setInput(dishes);
 * </pre>
 *
 * <p>The tree, its order, what is open and chosen are kept here. The page gets the rows near those in sight and asks for
 * others as it is scrolled, so a table costs the same with a hundred rows and with ten thousand. Rows are found again by
 * {@code equals}, so after {@link #setInput} with fresh objects the same ones are open and chosen.</p>
 *
 * <p>An engine takes a second to start, so a disposed table leaves its page to the next one. {@link #prewarm} starts the
 * first before anybody waits for it.</p>
 */
public class WebTable<T> extends Composite {

    /** Kept for the next tables: one on the screen, one being opened instead of it. */
    private static final int SPARE_PAGES = 2;
    /** Rows go to the page in blocks of this many, as in table.html. */
    private static final int BLOCK = 40;

    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    private static final Deque<Page> spare = new ArrayDeque<>();
    /** Never shown, the parent of the spare pages. */
    private static Shell store;
    /** Never repeats: an answer of a page may be late, when the table has other rows or the page another table. */
    private static int lastRow;

    private final List<WebTableColumn<T>> columns = new ArrayList<>();
    private final List<Row<T>> rows = new ArrayList<>();
    private final Set<T> open = new HashSet<>();
    private final List<Consumer<T>> selectionListeners = new ArrayList<>();
    private final List<Consumer<T>> openListeners = new ArrayList<>();
    private final List<Runnable> pageListeners = new ArrayList<>();
    private final List<Runnable> engineFailedListeners = new ArrayList<>();

    private Collection<? extends T> input = Collections.emptyList();
    private Function<? super T, ? extends Collection<? extends T>> children = element -> Collections.emptyList();
    private Function<? super T, String> rowStyle = element -> null;
    private String emptyText = "";
    private WebTableColumn<T> sorted;
    private boolean backwards;
    private T selection;
    private int page = 1;
    private int pageCount = 1;
    /** The block of the first row in sight. */
    private int sight;

    private Page view;
    /** Everything goes to the page at the end of this turn. */
    private boolean pending;

    public WebTable(Composite parent) {
        super(parent, SWT.NONE);
        setLayout(new FillLayout());
        view = Page.take(this);
        addDisposeListener(e -> view.leave());
        changed();
    }

    /** Starts an engine for the first table. */
    public static void prewarm(Display display) {
        if (spare.isEmpty()) {
            spare.push(new Page(store(display)));
        }
    }

    /** @param value its {@code toString()} is shown */
    public WebTableColumn<T> addColumn(String title, Function<? super T, ?> value) {
        return add(new WebTableColumn<>(this, title, value, null));
    }

    /** @param ticked stores the new state, the row is read again after it */
    public WebTableColumn<T> addCheckColumn(String title, Function<? super T, Boolean> value, BiConsumer<? super T, Boolean> ticked) {
        return add(new WebTableColumn<>(this, title, value, ticked));
    }

    private WebTableColumn<T> add(WebTableColumn<T> column) {
        columns.add(column);
        changed();
        return column;
    }

    /** Asked for the rows that are shown only, to know whether they open, and for what is in an opened one. */
    public void setChildren(Function<? super T, ? extends Collection<? extends T>> children) {
        this.children = children;
        changed();
    }

    /** {@code group}, {@code strong}, {@code muted}, {@code danger}; {@code note}, the first column over the whole width. */
    public void setRowStyle(Function<? super T, String> rowStyle) {
        this.rowStyle = rowStyle;
        changed();
    }

    /** Shown when there are no rows. */
    public void setEmptyText(String emptyText) {
        this.emptyText = emptyText;
        changed();
    }

    public void setInput(Collection<? extends T> input) {
        this.input = input;
        changed();
    }

    /** Reads everything again. */
    public void refresh() {
        changed();
    }

    /** Reads the row of this element again. */
    public void update(T element) {
        flush();
        for (int i = 0; i < rows.size(); i++) {
            Row<T> row = rows.get(i);
            if (row.element.equals(element)) {
                rows.set(i, new Row<>(row.id, element, row.level));
                push("splice", splice(i, 1, 1, i + 1));
            }
        }
    }

    public void sort(WebTableColumn<T> column, boolean backwards) {
        sorted = column;
        this.backwards = backwards;
        sight = 0;
        changed();
    }

    public void setExpanded(T element, boolean expanded) {
        flush();
        if (!(expanded ? open.add(element) : open.remove(element))) {
            return;
        }
        for (int i = 0; i < rows.size(); i++) {
            Row<T> row = rows.get(i);
            if (!row.element.equals(element)) {
                continue;
            }
            int end = i + 1;
            while (end < rows.size() && rows.get(end).level > row.level) {
                end++;
            }
            List<Row<T>> fresh = new ArrayList<>();
            fresh.add(row);
            if (expanded) {
                addRows(children.apply(row.element), row.level + 1, fresh);
            }
            List<Row<T>> old = rows.subList(i, end);
            int removed = old.size();
            old.clear();
            rows.addAll(i, fresh);
            push("splice", splice(i, removed, fresh.size(), i + 4 * BLOCK));
        }
        if (!expanded && selection != null && rowOf(selection) == null) {
            select(element); // what was chosen inside is not seen any more
        }
    }

    public boolean isExpanded(T element) {
        return open.contains(element);
    }

    public void expandAll() {
        openAll(input);
        changed();
    }

    private void openAll(Collection<? extends T> elements) {
        for (T element : elements) {
            Collection<? extends T> inside = children.apply(element);
            if (!inside.isEmpty()) {
                open.add(element);
                openAll(inside);
            }
        }
    }

    public void collapseAll() {
        open.clear();
        changed();
    }

    /** @return {@code null} when nothing is chosen or it is not among the rows */
    public T getSelection() {
        flush();
        return selection;
    }

    /** Listeners are not told. The row is scrolled to. */
    public void setSelection(T element) {
        flush();
        Row<T> row = element == null ? null : rowOf(element);
        selection = row == null ? null : row.element;
        int at = rows.indexOf(row);
        if (at >= 0 && Math.abs(at / BLOCK - sight) > 1) {
            sight = at / BLOCK;
            pushSight();
        }
        push("select", choice(row));
    }

    /** Told of what the person chose. */
    public void addSelectionListener(Consumer<T> listener) {
        selectionListeners.add(listener);
    }

    /** A double tap, or Enter, on a row that has nothing inside. */
    public void addOpenListener(Consumer<T> listener) {
        openListeners.add(listener);
    }

    /** Told when {@link #getPage} or {@link #getPageCount} changes. */
    public void addPageListener(Runnable listener) {
        pageListeners.add(listener);
    }

    /** The first is 1. */
    public int getPage() {
        return page;
    }

    public int getPageCount() {
        return pageCount;
    }

    public void showPage(int page) {
        push("page", page);
    }

    /** There is no WebView2 here, or it does not start any more: show something else. */
    public void addEngineFailedListener(Runnable listener) {
        engineFailedListeners.add(listener);
    }

    WebViewComposite getBrowser() {
        return view.web;
    }

    /** Collects the changes of one turn: columns, styles and rows are set one after another. */
    void changed() {
        if (!pending) {
            pending = true;
            getDisplay().asyncExec(() -> {
                if (!isDisposed()) {
                    flush();
                }
            });
        }
    }

    private void flush() {
        if (!pending) {
            return;
        }
        pending = false;
        rows.clear();
        addRows(input, 0, rows);
        Row<T> chosen = selection == null ? null : rowOf(selection);
        selection = chosen == null ? null : chosen.element;
        pushAll();
    }

    private void addRows(Collection<? extends T> elements, int level, List<Row<T>> to) {
        List<T> ordered = new ArrayList<>(elements);
        if (sorted != null) {
            Comparator<? super T> order = sorted.order;
            ordered.sort(backwards ? order.reversed() : order);
        }
        for (T element : ordered) {
            to.add(new Row<>(++lastRow, element, level));
            if (open.contains(element)) {
                addRows(children.apply(element), level + 1, to);
            }
        }
    }

    private Row<T> rowOf(T element) {
        return rows.stream().filter(row -> row.element.equals(element)).findFirst().orElse(null);
    }

    private void pushAll() {
        List<Object> heads = new ArrayList<>();
        for (WebTableColumn<T> column : columns) {
            Map<String, Object> head = new HashMap<>();
            head.put("title", column.title);
            head.put("width", column.width);
            head.put("right", column.right);
            head.put("optional", column.optional);
            head.put("sortable", column.order != null);
            head.put("editable", column.editor != null);
            head.put("sorted", column != sorted ? 0 : backwards ? -1 : 1);
            heads.add(head);
        }
        Row<T> chosen = selection == null ? null : rowOf(selection);
        sight = Math.min(sight, rows.size() / BLOCK);
        Map<String, Object> all = part((sight - 1) * BLOCK, (sight + 3) * BLOCK);
        all.put("columns", heads);
        all.put("selected", chosen == null ? null : chosen.id);
        all.put("empty", emptyText);
        push("table", all);
    }

    private void pushSight() {
        push("rows", part((sight - 1) * BLOCK, (sight + 3) * BLOCK));
    }

    /** @param to the page has forgotten what came after the change, or never had it: it gets the rows up to here */
    private Map<String, Object> splice(int at, int removed, int added, int to) {
        Map<String, Object> splice = part(at, to);
        splice.put("removed", removed);
        splice.put("added", added);
        return splice;
    }

    private Map<String, Object> part(int from, int to) {
        int first = Math.max(0, from);
        Map<String, Object> part = new HashMap<>();
        part.put("at", first);
        part.put("rows", toPage(rows.subList(first, Math.max(first, Math.min(to, rows.size())))));
        part.put("count", rows.size());
        part.put("tree", rows.stream().anyMatch(row -> row.level > 0 || !children.apply(row.element).isEmpty()));
        return part;
    }

    private Map<String, Object> choice(Row<T> row) {
        Map<String, Object> choice = new HashMap<>();
        choice.put("id", row == null ? null : row.id);
        choice.put("at", rows.indexOf(row));
        return choice;
    }

    /** Number, level, 0 without children / 1 closed / 2 open, style, cells; a cell with a style is a pair. */
    private List<Object> toPage(List<Row<T>> rows) {
        List<Object> result = new ArrayList<>(rows.size());
        for (Row<T> row : rows) {
            Object[] cells = new Object[columns.size()];
            for (int i = 0; i < cells.length; i++) {
                WebTableColumn<T> column = columns.get(i);
                Object value = column.value.apply(row.element);
                Object shown = value == null || value instanceof Boolean ? value : value.toString();
                String style = column.style == null ? null : column.style.apply(row.element);
                cells[i] = style == null ? shown : new Object[]{shown, style};
            }
            int state = children.apply(row.element).isEmpty() ? 0 : open.contains(row.element) ? 2 : 1;
            result.add(new Object[]{row.id, row.level, state, rowStyle.apply(row.element), cells});
        }
        return result;
    }

    private void push(String channel, Object data) {
        if (view.loaded) { // else the page gets everything when it is
            view.web.pushData(channel, GSON.toJson(data));
        }
    }

    /** @param args what happened, the row, the column, the value */
    private void heard(String[] args) {
        if (args[0].equals("page")) {
            page = Integer.parseInt(args[1]);
            pageCount = Integer.parseInt(args[2]);
            new ArrayList<>(pageListeners).forEach(Runnable::run);
            return;
        }
        if (args[0].equals("sort")) {
            WebTableColumn<T> column = columns.get(Integer.parseInt(args[2]));
            sort(column, column == sorted && !backwards);
            return;
        }
        if (args[0].equals("sight")) {
            sight = Integer.parseInt(args[1]);
            if (args[2].equals("true")) {
                pushSight();
            }
            return;
        }
        if (args[0].equals("key")) {
            key(args[3], Integer.parseInt(args[2]));
            return;
        }
        int id = Integer.parseInt(args[1]);
        T element = rows.stream().filter(row -> row.id == id).map(row -> row.element).findFirst().orElse(null);
        if (element == null) {
            return; // replaced while the person was tapping it
        }
        switch (args[0]) {
            case "select":
                select(element);
                break;
            case "toggle":
                setExpanded(element, !open.contains(element));
                break;
            case "enter":
                if (!children.apply(element).isEmpty()) {
                    setExpanded(element, !open.contains(element));
                    break;
                }
                // fall through
            case "open":
                new ArrayList<>(openListeners).forEach(listener -> listener.accept(element));
                break;
            case "tick":
                try {
                    columns.get(Integer.parseInt(args[2])).ticked.accept(element, Boolean.valueOf(args[3]));
                } finally {
                    reread(element);
                }
                break;
            case "edit":
                String wrong = columns.get(Integer.parseInt(args[2])).editor.apply(element, args[3]);
                if (wrong == null) {
                    reread(element);
                } else if (!isDisposed()) {
                    push("rejected", wrong);
                }
                break;
            default:
                throw new IllegalArgumentException(args[0]);
        }
    }

    private void key(String key, int perPage) {
        T chosen = getSelection();
        Row<T> row = chosen == null ? null : rowOf(chosen);
        int at = rows.indexOf(row);
        int to = at;
        switch (key) {
            case "ArrowDown": to = at + 1; break;
            case "ArrowUp": to = at - 1; break;
            case "PageDown": to = at + perPage; break;
            case "PageUp": to = at - perPage; break;
            case "Home": to = 0; break;
            case "End": to = rows.size() - 1; break;
            case "ArrowRight": setExpanded(at, true); return;
            case "ArrowLeft": setExpanded(at, false); return;
            default: throw new IllegalArgumentException(key);
        }
        to = Math.max(0, Math.min(rows.size() - 1, to));
        if (to != at && !rows.isEmpty()) {
            T element = rows.get(to).element;
            setSelection(element);
            new ArrayList<>(selectionListeners).forEach(listener -> listener.accept(element));
        }
    }

    private void setExpanded(int at, boolean expanded) {
        if (at >= 0 && !children.apply(rows.get(at).element).isEmpty()) {
            setExpanded(rows.get(at).element, expanded);
        }
    }

    /** The program has had its say and may have closed the table. */
    private void reread(T element) {
        if (!isDisposed()) {
            update(element);
        }
    }

    private void select(T element) {
        selection = element;
        Row<T> row = rowOf(element);
        push("select", choice(row));
        new ArrayList<>(selectionListeners).forEach(listener -> listener.accept(element));
    }

    private static Shell store(Display display) {
        if (store == null || store.isDisposed()) {
            store = new Shell(display, SWT.NO_TRIM);
        }
        return store;
    }

    @RequiredArgsConstructor
    private static final class Row<T> {
        final int id;
        final T element;
        final int level;
    }

    /** One engine with the page of a table in it, goes from table to table. */
    private static final class Page {
        final WebViewComposite web;
        boolean loaded;
        boolean failed;
        WebTable<?> table;

        Page(Composite parent) {
            web = new WebViewComposite(parent, SWT.NONE);
            Display display = web.getDisplay();
            web.onEvent("tableEvent", args -> display.asyncExec(() -> {
                if (table != null) {
                    table.heard(args);
                }
            }));
            web.addPageLoadedListener(() -> { // of a restarted engine too
                loaded = true;
                if (table != null) {
                    table.pushAll();
                }
            });
            web.addEngineFailedListener(() -> {
                failed = true;
                if (table != null) {
                    new ArrayList<>(table.engineFailedListeners).forEach(Runnable::run);
                }
            });
            web.setText(WebViewPopup.readResource("table.html"));
        }

        static Page take(WebTable<?> table) {
            Page page = null;
            while (page == null && !spare.isEmpty()) {
                page = spare.pop();
                if (page.failed || page.web.isDisposed()) {
                    page = null;
                }
            }
            if (page == null) {
                page = new Page(table);
            } else {
                page.web.setParent(table);
            }
            page.table = table;
            return page;
        }

        void leave() {
            table = null;
            if (failed || web.isDisposed() || spare.size() >= SPARE_PAGES) {
                return; // goes with its table
            }
            web.setParent(store(web.getDisplay()));
            if (loaded) {
                web.pushData("table", "{\"columns\":[],\"at\":0,\"rows\":[],\"count\":0,\"tree\":false,\"selected\":null,\"empty\":\"\"}");
            }
            spare.push(this);
        }
    }
}
