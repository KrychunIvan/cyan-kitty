package ua.wildwinner.cyankitty.swtbot.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A lazy, immutable query over the live widget tree - Playwright's Locator for SWT. Matches only
 * visible controls, re-resolves on every call, and each refinement returns a new locator:
 * <pre>
 *   page.locator("BaseSquareButton").hasText("Доставка").inShell("Main").click();
 *   page.locator("Table").first().openRow(0);
 * </pre>
 * Actions and assertions look once - nothing waits implicitly; wait where the UI is slow with
 * {@link #waitFor}/{@link #waitForHidden} or {@link SwtPage#waitUntil}. An action needs exactly one
 * enabled match (more is a strict-mode violation unless narrowed with {@link #nth}) and addresses it
 * by its {@code /widgets} index with a type guard, so a tree that changed in between is re-read
 * rather than acted on.
 */
public final class Locator {

    private final SwtPage page;
    private String type;
    private String text;
    private String textPart;
    private String dataPart;
    private String shellTitle;
    /** null = all matches; negative counts from the end. */
    private Integer nth;

    Locator(SwtPage page) {
        this.page = page;
    }

    private Locator copy() {
        Locator l = new Locator(page);
        l.type = type;
        l.text = text;
        l.textPart = textPart;
        l.dataPart = dataPart;
        l.shellTitle = shellTitle;
        l.nth = nth;
        return l;
    }

    // ---- refinements -------------------------------------------------------------------------------

    /** Class or any superclass has this simple name. */
    public Locator ofType(String simpleName) {
        Locator l = copy();
        l.type = simpleName;
        return l;
    }

    /** Text equals, trimmed. */
    public Locator withText(String exact) {
        Locator l = copy();
        l.text = exact.trim();
        return l;
    }

    /** Text contains. */
    public Locator hasText(String part) {
        Locator l = copy();
        l.textPart = part;
        return l;
    }

    /** {@code getData()} description contains, e.g. {@code "MenuItem#908285"} or {@code "\"Кава\""}. */
    public Locator hasData(String part) {
        Locator l = copy();
        l.dataPart = part;
        return l;
    }

    /** Only inside the shell with this title. */
    public Locator inShell(String title) {
        Locator l = copy();
        l.shellTitle = title;
        return l;
    }

    /** The n-th match (0-based, tree order); negative counts from the end. */
    public Locator nth(int index) {
        Locator l = copy();
        l.nth = index;
        return l;
    }

    public Locator first() {
        return nth(0);
    }

    public Locator last() {
        return nth(-1);
    }

    // ---- actions -----------------------------------------------------------------------------------

    /** Fires {@code SWT.Selection} - what a click does to a Button or a SquareButton tile. */
    public void click() {
        act("click", node -> "/select?index=" + node.index + guard(node));
    }

    /**
     * Real OS mouse click at the centre (Playwright's click): the native widget handles it itself -
     * Button fires Selection, check box toggles, Combo drops down. Moves the user's real cursor and
     * refuses when another window covers the control; {@link #click} needs neither screen nor mouse.
     */
    public void nativeClick() {
        act("nativeClick", node -> "/native-click?index=" + node.index + guard(node));
    }

    /** Mouse down/up at the centre - for canvas widgets that listen to the mouse, not to Selection. */
    public void tap() {
        act("tap", node -> "/select?index=" + node.index + "&tap" + guard(node));
    }

    /** Context-menu request (MenuDetect) - a right click or a long press, e.g. a card's long tap. */
    public void menu() {
        act("menu", node -> "/select?index=" + node.index + "&menu" + guard(node));
    }

    public void fill(String value) {
        act("fill", node -> "/text?tree=" + node.index + "&value=" + SwtPage.encode(value) + guard(node));
    }

    /** ENTER / TAB / ESC / F1..F12, posted to this control. */
    public void press(String key) {
        act("press", node -> "/key?tree=" + node.index + "&value=" + SwtPage.encode(key) + guard(node));
    }

    /** Combo / List entry, Table row (first column) or ToolBar item (text or tooltip) by its text. */
    public void selectOption(String option) {
        act("selectOption", node -> "/select?index=" + node.index
                + (node.is("Combo") ? "&value=" : "&item=") + SwtPage.encode(option) + guard(node));
    }

    /** Selects a Table row / top-level Tree item. */
    public void selectRow(int row) {
        act("selectRow", node -> "/select?index=" + node.index + "&row=" + row + guard(node));
    }

    /** Selects and opens (double-click / Enter) a Table row / top-level Tree item. */
    public void openRow(int row) {
        act("openRow", node -> "/select?index=" + node.index + "&row=" + row + "&open" + guard(node));
    }

    public void scrollIntoView() {
        act("scrollIntoView", node -> "/scroll?index=" + node.index + guard(node));
    }

    // ---- waiting -----------------------------------------------------------------------------------

    /** Waits up to {@code timeoutMs} until something matches; returns this for chaining an action. */
    public Locator waitFor(long timeoutMs) {
        page.waitUntil(this + " to be visible", this::isVisible, timeoutMs);
        return this;
    }

    /** Waits up to {@code timeoutMs} until nothing matches. */
    public void waitForHidden(long timeoutMs) {
        page.waitUntil(this + " to be hidden", () -> !isVisible(), timeoutMs);
    }

    // ---- queries -----------------------------------------------------------------------------------

    public List<SwtNode> all() {
        return resolve(page.snapshot());
    }

    public int count() {
        return all().size();
    }

    public boolean isVisible() {
        return !all().isEmpty();
    }

    public String textContent() {
        return single("textContent").text;
    }

    /** Table rows (cells joined by " | "), Tree top-level items, Combo/List entries. */
    public List<String> items() {
        return single("items").items;
    }

    // ---- resolution --------------------------------------------------------------------------------

    List<SwtNode> resolve(List<SwtNode> snapshot) {
        Map<Integer, String> shellTitles = new HashMap<>();
        for (SwtNode node : snapshot) {
            if (node.depth == 0) {
                shellTitles.put(node.shell, node.text);
            }
        }
        List<SwtNode> found = new ArrayList<>();
        for (SwtNode node : snapshot) {
            if (node.visible()
                    && (type == null || node.is(type))
                    && (text == null || text.equals(node.text.trim()))
                    && (textPart == null || node.text.contains(textPart))
                    && (dataPart == null || node.data.contains(dataPart))
                    && (shellTitle == null || shellTitle.equals(shellTitles.get(node.shell)))) {
                found.add(node);
            }
        }
        if (nth == null) {
            return found;
        }
        int i = nth < 0 ? found.size() + nth : nth;
        List<SwtNode> one = new ArrayList<>();
        if (i >= 0 && i < found.size()) {
            one.add(found.get(i));
        }
        return one;
    }

    /** Exactly one match right now, enabled or not. */
    private SwtNode single(String action) {
        return one(action, resolve(page.snapshot()));
    }

    private SwtNode one(String action, List<SwtNode> found) {
        if (found.size() != 1) {
            throw new SwtBridgeException(action + ": " + this + (found.isEmpty() ? " matched nothing"
                    : " matched " + found.size() + " controls (strict mode), narrow it with nth()/inShell(): " + found));
        }
        return found.get(0);
    }

    /**
     * Sends {@code request(node)} to the one enabled match - right now, no waiting (see
     * {@link #waitFor}). A "stale index" refusal means the tree moved between read and act: look again,
     * a couple of times.
     */
    private void act(String action, Function<SwtNode, String> request) {
        for (int attempt = 1; ; attempt++) {
            SwtNode node = one(action, resolve(page.snapshot()));
            if (!node.enabled()) {
                throw new SwtBridgeException(action + ": " + this + " is disabled: " + node);
            }
            try {
                page.get(request.apply(node));
                return;
            } catch (SwtBridgeException e) {
                if (attempt == 3 || !e.getMessage().contains("stale index")) {
                    throw e;
                }
            }
        }
    }

    private static String guard(SwtNode node) {
        return "&guard=" + SwtPage.encode(node.type());
    }

    SwtPage page() {
        return page;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder("locator(").append(type == null ? "*" : type).append(')');
        if (text != null) {
            sb.append(".withText(\"").append(text).append("\")");
        }
        if (textPart != null) {
            sb.append(".hasText(\"").append(textPart).append("\")");
        }
        if (dataPart != null) {
            sb.append(".hasData(\"").append(dataPart).append("\")");
        }
        if (shellTitle != null) {
            sb.append(".inShell(\"").append(shellTitle).append("\")");
        }
        if (nth != null) {
            sb.append(".nth(").append(nth).append(')');
        }
        return sb.toString();
    }
}
