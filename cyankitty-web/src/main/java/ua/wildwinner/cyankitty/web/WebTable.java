package ua.wildwinner.cyankitty.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.RequiredArgsConstructor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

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
    private final List<Consumer<T>> doubleTapListeners = new ArrayList<>();
    private final List<BiConsumer<T, Integer>> tapListeners = new ArrayList<>();
    private final List<Consumer<T>> swipeListeners = new ArrayList<>();
    private final List<BiConsumer<T, Boolean>> expandListeners = new ArrayList<>();
    private final List<Runnable> pageListeners = new ArrayList<>();
    private final List<Runnable> engineFailedListeners = new ArrayList<>();

    private Collection<? extends T> input = Collections.emptyList();
    private Function<? super T, ? extends Collection<? extends T>> children = element -> Collections.emptyList();
    /** {@code null} to look into the children. */
    private Predicate<? super T> opens;
    private Function<? super T, String> rowStyle = element -> null;
    private String emptyText = "";
    private WebTableColumn<T> sorted;
    private boolean backwards;
    private List<T> selection = new ArrayList<>();
    /** Where a range begins. */
    private T anchor;
    private boolean multi;
    private boolean wrap;
    private boolean headerVisible = true;
    private FontData textFont;
    private int page = 1;
    private int pageCount = 1;
    private int perPage = 1;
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
        addListener(SWT.KeyDown, e -> {
            String key = keyName(e.keyCode);
            if (key != null) {
                key(key);
            }
        });
        addListener(SWT.Traverse, e -> {
            if (keyName(e.keyCode) != null) {
                e.doit = false; // the arrows are ours, not a way to the next control
            }
        });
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
        return add(new WebTableColumn<>(this, value, null).title(title));
    }

    /** @param ticked stores the new state, the row is read again after it */
    public WebTableColumn<T> addCheckColumn(String title, Function<? super T, Boolean> value, BiConsumer<? super T, Boolean> ticked) {
        return add(new WebTableColumn<>(this, value, ticked).title(title));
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

    /** For children that are dear to ask for: whether there are any. */
    void setOpens(Predicate<? super T> opens) {
        this.opens = opens;
    }

    private boolean opens(T element) {
        return opens == null ? !children.apply(element).isEmpty() : opens.test(element);
    }

    /** Ctrl and Shift choose several rows, as in every table. */
    public void setMulti(boolean multi) {
        this.multi = multi;
        changed();
    }

    /**
     * Rows as high as their texts need. The page gets all of them then, not only those near: for a bill or a report
     * of a day, not for ten thousand.
     */
    public void setWrap(boolean wrap) {
        this.wrap = wrap;
        changed();
    }

    public void setHeaderVisible(boolean visible) {
        headerVisible = visible;
        changed();
    }

    /** One the person has set for this table; {@code null} for that of the theme. Rows and columns grow with it. */
    public void setTextFont(Font font) {
        textFont = font == null ? null : font.getFontData()[0];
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
        if (!expanded && !selection.isEmpty()) {
            selection.removeIf(chosen -> rowOf(chosen) == null);
            if (selection.isEmpty()) {
                select(element, "one"); // what was chosen inside is not seen any more
            }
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
            if (opens(element)) {
                open.add(element);
                openAll(children.apply(element));
            }
        }
    }

    /** Opens these and closes all others. */
    void setOpen(Collection<? extends T> elements) {
        open.clear();
        open.addAll(elements);
        changed();
    }

    /** Told of what the person opens and closes. */
    public void addExpandListener(BiConsumer<T, Boolean> listener) {
        expandListeners.add(listener);
    }

    public void collapseAll() {
        open.clear();
        changed();
    }

    /** @return {@code null} when nothing is chosen or it is not among the rows */
    public T getSelection() {
        flush();
        return selection.isEmpty() ? null : selection.get(0);
    }

    /** All that are chosen, in the order of choosing. */
    public List<T> getSelected() {
        flush();
        return new ArrayList<>(selection);
    }

    /** Listeners are not told. The row is scrolled to. */
    public void setSelection(T element) {
        setSelected(element == null ? Collections.emptyList() : Collections.singletonList(element), true);
    }

    /** @param reveal scroll to the first of them */
    public void setSelected(Collection<? extends T> elements, boolean reveal) {
        flush();
        List<T> chosen = elements.stream().map(this::rowOf).filter(Objects::nonNull).map(row -> row.element)
                .limit(multi ? Integer.MAX_VALUE : 1).collect(Collectors.toList());
        if (!reveal && chosen.equals(selection)) {
            return;
        }
        selection = chosen;
        anchor = getSelection();
        if (reveal && anchor != null) {
            reveal(anchor);
        }
        push("select", chosenRows());
    }

    /** Scrolls to the row. */
    public void reveal(T element) {
        flush();
        int at = indexOf(element);
        if (at < 0) {
            return;
        }
        if (!wrap && Math.abs(at / BLOCK - sight) > 1) {
            sight = at / BLOCK;
            pushSight();
        }
        push("show", at);
    }

    /** @param rows how many further down, less than zero is up */
    public void scroll(int rows) {
        push("scroll", rows);
    }

    /** The rows under the same parent in the order they are shown, with this one: for moving it up and down. */
    public List<T> getSiblings(T element) {
        int at = indexOf(element);
        List<T> siblings = new ArrayList<>();
        if (at < 0) {
            return siblings;
        }
        int level = rows.get(at).level;
        int first = at;
        while (first > 0 && rows.get(first - 1).level >= level) {
            first--;
        }
        for (int i = first; i < rows.size() && rows.get(i).level >= level; i++) {
            if (rows.get(i).level == level) {
                siblings.add(rows.get(i).element);
            }
        }
        return siblings;
    }

    int getColumnCount() {
        return columns.size();
    }

    /** Begins to edit, as a tap on the cell does. */
    public void edit(T element, WebTableColumn<T> column) {
        flush();
        Row<T> row = rowOf(element);
        if (row != null) {
            reveal(element);
            view.web.forceFocus(); // else the keys go to the window
            push("edit", new int[]{row.id, columns.indexOf(column)});
        }
    }

    /** Of the rows seen when scrolled through, those in closed ones are not counted. */
    public int getItemCount() {
        flush();
        return rows.size();
    }

    /** @return {@code null} when there is no such row */
    public T getElementAt(int index) {
        flush();
        return index < 0 || index >= rows.size() ? null : rows.get(index).element;
    }

    /** @return -1 when it is not among the rows */
    public int indexOf(T element) {
        flush();
        return rows.indexOf(rowOf(element));
    }

    /** Told of what the person chose. */
    public void addSelectionListener(Consumer<T> listener) {
        selectionListeners.add(listener);
    }

    /** A double tap, or Enter, on a row that has nothing inside. */
    public void addOpenListener(Consumer<T> listener) {
        openListeners.add(listener);
    }

    /** A double tap on any row, also on one that opens. */
    void addDoubleTapListener(Consumer<T> listener) {
        doubleTapListeners.add(listener);
    }

    /**
     * Every tap, with the number of the column: also on the chosen row, and with {@code null} on the empty place under
     * the rows. The selection is still the one before the tap.
     */
    public void addTapListener(BiConsumer<T, Integer> listener) {
        tapListeners.add(listener);
    }

    /** A finger drawn along the row. */
    public void addSwipeListener(Consumer<T> listener) {
        swipeListeners.add(listener);
        changed();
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
        selection = selection.stream().map(this::rowOf).filter(Objects::nonNull).map(row -> row.element).collect(Collectors.toList());
        pushAll();
    }

    private void addRows(Collection<? extends T> elements, int level, List<Row<T>> to) {
        List<T> ordered = new ArrayList<>(elements);
        if (sorted != null && sorted.order != null) {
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
        Row<T> equal = null;
        for (Row<T> row : rows) {
            if (row.element == element) {
                return row; // there may be another just like it
            }
            if (equal == null && row.element.equals(element)) {
                equal = row;
            }
        }
        return equal;
    }

    private void pushAll() {
        List<Object> heads = new ArrayList<>();
        for (WebTableColumn<T> column : columns) {
            Map<String, Object> head = new HashMap<>();
            head.put("title", column.title);
            head.put("width", column.width);
            head.put("right", column.right);
            head.put("optional", column.optional);
            head.put("center", column.center);
            head.put("secret", column.secret);
            head.put("gone", !column.visible);
            head.put("sortable", column.order != null || column.titleListener != null);
            head.put("editable", column.editor != null);
            head.put("sorted", column != sorted ? 0 : backwards ? -1 : 1);
            heads.add(head);
        }
        sight = Math.min(sight, rows.size() / BLOCK);
        Map<String, Object> all = part((sight - 1) * BLOCK, (sight + 3) * BLOCK);
        all.put("columns", heads);
        all.put("selected", chosenRows());
        all.put("empty", emptyText);
        all.put("multi", multi);
        all.put("wrap", wrap);
        all.put("header", headerVisible);
        all.put("swipe", !swipeListeners.isEmpty());
        all.put("font", textFont == null ? null : WebTableCell.font(textFont, getDisplay()));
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
        int first = Math.max(0, wrap ? Math.min(from, 0) : from);
        int last = wrap ? rows.size() : Math.max(first, Math.min(to, rows.size()));
        Map<String, Object> part = new HashMap<>();
        part.put("at", first);
        part.put("images", view.images);
        part.put("rows", toPage(rows.subList(first, last)));
        part.put("count", rows.size());
        part.put("tree", rows.stream().anyMatch(row -> row.level > 0 || opens(row.element)));
        return part;
    }

    private List<Integer> chosenRows() {
        return selection.stream().map(this::rowOf).map(row -> row.id).collect(Collectors.toList());
    }

    /**
     * Number, level, 0 without children / 1 closed / 2 open, style, cells; a cell with a style is a pair, with
     * a look of its own an object.
     */
    private List<Object> toPage(List<Row<T>> rows) {
        List<Object> result = new ArrayList<>(rows.size());
        for (Row<T> row : rows) {
            Object[] cells = new Object[columns.size()];
            for (int i = 0; i < cells.length; i++) {
                WebTableColumn<T> column = columns.get(i);
                Object value = column.value.apply(row.element);
                if (value instanceof WebTableCell) {
                    cells[i] = ((WebTableCell) value).toPage(view::idOf);
                    continue;
                }
                Object shown = value == null || value instanceof Boolean ? value : value.toString();
                String style = column.style == null ? null : column.style.apply(row.element);
                cells[i] = style == null ? shown : new Object[]{shown, style};
            }
            int state = !opens(row.element) ? 0 : open.contains(row.element) ? 2 : 1;
            result.add(new Object[]{row.id, row.level, state, rowStyle.apply(row.element), cells});
        }
        return result;
    }

    private void push(String channel, Object data) {
        if (view.loaded) { // else the page gets everything when it is
            view.web.pushData(channel, GSON.toJson(data));
            view.images.clear(); // they stay in the page
        }
    }

    /** @param args what happened, the row, the column, the value */
    private void heard(String[] args) {
        if (args[0].equals("page")) {
            page = Integer.parseInt(args[1]);
            pageCount = Integer.parseInt(args[2]);
            perPage = Integer.parseInt(args[3]);
            new ArrayList<>(pageListeners).forEach(Runnable::run);
            return;
        }
        if (args[0].equals("sort")) {
            WebTableColumn<T> column = columns.get(Integer.parseInt(args[2]));
            if (column.titleListener != null) {
                column.titleListener.run();
            } else {
                sort(column, column == sorted && !backwards);
            }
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
            key(args[3]);
            return;
        }
        if (args[0].equals("focus")) {
            takeFocus();
            return;
        }
        int id = Integer.parseInt(args[1]);
        T element = rows.stream().filter(row -> row.id == id).map(row -> row.element).findFirst().orElse(null);
        if (args[0].equals("tap") && (element != null || id == 0)) {
            if (args[3].equals("false")) { // nothing is edited
                takeFocus();
            }
            int column = Integer.parseInt(args[2]);
            new ArrayList<>(tapListeners).forEach(listener -> listener.accept(element, column));
            return;
        }
        if (args[0].equals("menu") && (element != null || id == 0)) {
            menu(element, Integer.parseInt(args[2]), Integer.parseInt(args[3]));
            return;
        }
        if (element == null) {
            return; // replaced while the person was tapping it
        }
        switch (args[0]) {
            case "select":
                select(element, args[3]);
                break;
            case "toggle":
                toggle(element);
                break;
            case "double":
                new ArrayList<>(doubleTapListeners).forEach(listener -> listener.accept(element));
                if (!isDisposed()) {
                    enter(element);
                }
                break;
            case "swipe":
                new ArrayList<>(swipeListeners).forEach(listener -> listener.accept(element));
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

    /**
     * The page has the focus after a tap, and the keys with it: shortcuts and the scanner of the program would not
     * hear them. So the focus comes back to SWT, and the arrows are handled here.
     */
    private void takeFocus() {
        if (getDisplay().getActiveShell() == getShell()) {
            forceFocus();
        }
    }

    private void menu(T element, int x, int y) {
        if (element != null && !selection.contains(element)) {
            select(element, "one");
        }
        if (isDisposed()) {
            return;
        }
        Point place = toDisplay(x, y);
        Event event = new Event();
        event.x = place.x;
        event.y = place.y;
        event.data = element;
        notifyListeners(SWT.MenuDetect, event);
        if (event.doit && !isDisposed() && getMenu() != null) {
            getMenu().setLocation(place);
            getMenu().setVisible(true);
        }
    }

    private void toggle(T element) {
        boolean expanded = !open.contains(element);
        setExpanded(element, expanded);
        if (!isDisposed()) {
            new ArrayList<>(expandListeners).forEach(listener -> listener.accept(element, expanded));
        }
    }

    private void enter(T element) {
        if (opens(element)) {
            toggle(element);
        } else {
            new ArrayList<>(openListeners).forEach(listener -> listener.accept(element));
        }
    }

    /** @return as the page calls it, {@code null} for a key that is not ours */
    private static String keyName(int keyCode) {
        switch (keyCode) {
            case SWT.ARROW_DOWN: return "ArrowDown";
            case SWT.ARROW_UP: return "ArrowUp";
            case SWT.ARROW_LEFT: return "ArrowLeft";
            case SWT.ARROW_RIGHT: return "ArrowRight";
            case SWT.PAGE_DOWN: return "PageDown";
            case SWT.PAGE_UP: return "PageUp";
            case SWT.HOME: return "Home";
            case SWT.END: return "End";
            case SWT.CR: case SWT.KEYPAD_CR: return "Enter";
            default: return null;
        }
    }

    private void key(String key) {
        T chosen = getSelection();
        int at = chosen == null ? -1 : indexOf(chosen);
        int to = at;
        switch (key) {
            case "ArrowDown": to = at + 1; break;
            case "ArrowUp": to = at - 1; break;
            case "PageDown": to = at + perPage; break;
            case "PageUp": to = at - perPage; break;
            case "Home": to = 0; break;
            case "End": to = rows.size() - 1; break;
            case "Enter":
                if (chosen != null) {
                    enter(chosen);
                }
                return;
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
        if (at >= 0 && opens(rows.get(at).element) && expanded != open.contains(rows.get(at).element)) {
            toggle(rows.get(at).element);
        }
    }

    /** The program has had its say and may have closed the table. */
    private void reread(T element) {
        if (!isDisposed()) {
            update(element);
        }
    }

    /** @param how {@code one}, {@code more} to add or take away, {@code range} from the last one */
    private void select(T element, String how) {
        int from = anchor == null ? -1 : indexOf(anchor);
        if (how.equals("range") && from >= 0) {
            int to = indexOf(element);
            selection = rows.subList(Math.min(from, to), Math.max(from, to) + 1).stream().map(row -> row.element).collect(Collectors.toList());
        } else if (how.equals("more")) {
            anchor = element;
            if (!selection.remove(element)) {
                selection.add(element);
            }
        } else {
            anchor = element;
            if (selection.equals(Collections.singletonList(element))) {
                return; // only a range begins here now
            }
            selection = new ArrayList<>(Collections.singletonList(element));
        }
        push("select", chosenRows());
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
        /** The numbers of the images the page has. */
        final Map<Image, Integer> known = new IdentityHashMap<>();
        /** Those it has not got yet. */
        final Map<Integer, String> images = new HashMap<>();
        int lastImage;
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
                known.clear();
                images.clear();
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

        int idOf(Image image) {
            known.keySet().removeIf(Image::isDisposed);
            return known.computeIfAbsent(image, fresh -> {
                images.put(++lastImage, WebTableCell.url(fresh));
                return lastImage;
            });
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
                web.pushData("table", "{\"columns\":[],\"at\":0,\"rows\":[],\"count\":0,\"tree\":false,\"selected\":[],\"empty\":\"\",\"header\":true}");
            }
            spare.push(this);
        }
    }
}
