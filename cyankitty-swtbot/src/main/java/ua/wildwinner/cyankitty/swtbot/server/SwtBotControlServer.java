package ua.wildwinner.cyankitty.swtbot.server;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.internal.win32.OS;
import org.eclipse.swt.internal.win32.TCHAR;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.swt.widgets.Tree;
import org.eclipse.swt.widgets.TreeItem;
import org.eclipse.swt.widgets.Widget;
import org.eclipse.swtbot.swt.finder.SWTBot;
import org.eclipse.swtbot.swt.finder.keyboard.Keystrokes;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotCombo;
import org.eclipse.swtbot.swt.finder.widgets.SWTBotText;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.wildwinner.cyankitty.swtbot.client.Scenario;
import ua.wildwinner.cyankitty.swtbot.client.SwtPage;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Localhost-only HTTP bridge that drives the live SWT UI, so the app can be exercised
 * programmatically ({@code curl localhost:7077/select?index=12}) or from UI tests through
 * {@code ua.wildwinner.cyankitty.swtbot.client.SwtPage}. Disabled by default; enable with system property / env
 * {@code swtbot.control=true}. Binds to {@code 127.0.0.1} only.
 *
 * <p>SWTBot actions must run OFF the UI thread (they {@code syncExec} internally); the HTTP
 * executor thread satisfies that. Everything addressed by a {@code /widgets} index is raw SWT on
 * the UI thread via {@link #runUi}.
 *
 * <p>Endpoints (all return text/plain; a failed request answers HTTP 500 {@code ERROR: ...}).
 * "tree index" is the {@code #N} from {@code /widgets} - the stable address; the SWTBot indices of
 * {@code /click}, {@code /combo?index} and {@code /text?bot} count only one widget kind and shift as
 * panes reveal and hide widgets.
 * <ul>
 *   <li>{@code GET  /widgets} - dump the widget tree of every shell ({@code #index}, type, text,
 *       state, and {@code data=} payload so a tile's MenuItem/MenuGroup is visible at a glance).
 *       {@code ?format=tsv} gives the machine form the client parses, one control per line:
 *       {@code index shell depth types text flags items data}.</li>
 *   <li>{@code POST /select?index=...} - fire {@code SWT.Selection} on the control at a tree index
 *       (geometry-free; how the app triggers menu actions). {@code Table}/{@code Tree}: {@code &row=N}
 *       selects that (top-level) row, {@code &open} also opens it; a Table row also by {@code &item=Text}
 *       (first column). {@code Combo}: {@code &value=Text} or {@code &item=N}. {@code List}:
 *       {@code &item=Text}. {@code ToolBar}: {@code &item=Text} - an item by text or tooltip. {@code &tap} clicks the control's centre, {@code &menu} fires MenuDetect (long press)
 *       instead. A check/radio button flips as on a real click.</li>
 *   <li>{@code GET  /shells} - list shell titles; the active one is marked {@code *}.</li>
 *   <li>{@code POST /activate-shell?title=...} - bring a shell to front.</li>
 *   <li>{@code POST /fill-screen?title=...} - stretch a shell over the screen's work area, not activating it.</li>
 *   <li>{@code POST /click?text=...} (or SWTBot {@code index}) - click a button via SWTBot.</li>
 *   <li>{@code POST /key?tree=N&value=ENTER} - post a key (ENTER/TAB/ESC/F1..F12, optional
 *       {@code &mask=CTRL+ALT}) to control N, or to the focus control without {@code tree}.
 *       {@code /key?index=N} is the legacy SWTBot keyboard, which dies on a RU_RU layout.</li>
 *   <li>{@code POST /combo?tree=N&value=...} (or SWTBot {@code label}/{@code index}) - select a combo value.</li>
 *   <li>{@code POST /text?index=N&value=...} - set text of the {@code Text} at tree index N
 *       ({@code bot=N} for SWTBot numbering).</li>
 *   <li>{@code POST /click-control?type=Canvas} - click a (random) point inside a canvas control
 *       found by class simple name; {@code nth}, {@code x}/{@code y} to target.</li>
 *   <li>{@code POST /clickAt?x=...&y=...} - click an absolute point (active-shell coords); over a webview the page
 *       clicks the element there (JS), since a webview gets no SWT mouse events.</li>
 *   <li>{@code POST /native-click?index=...} - real OS mouse click (Display.post) on control N, for
 *       native widgets that must react as to a user, not to a synthetic event.</li>
 *   <li>{@code POST /scroll?index=...} - scroll control N into view (nearest ScrolledComposite);
 *       on a ScrolledComposite itself pass {@code &y=} (and {@code &x=}) to set the origin.</li>
 *   <li>{@code GET  /screenshot?path=...} - capture the active (or topmost visible) shell to a PNG, also when covered.
 *       {@code &mark=N[,N]} outlines those controls in red, {@code &crop=N} keeps only that control, in whatever shell it is.
 *       {@code &copyArea=true} copies the screen instead: every visible shell of the app with a margin,
 *       popups and webviews as they are on screen (where they sit, what covers them).</li>
 *   <li>{@code GET  /message-box[?button=Да&timeout=MS]} - a native {@code MessageBox}: its title, text and
 *       buttons; with {@code button} presses that one. It runs a Win32 modal loop that starves every other
 *       endpoint, so it is reached without the UI thread; waits {@code timeout} ms (5000) for it to show.</li>
 *   <li>{@code GET  /idle?quiet=MS&timeout=MS} - wait until the UI thread is free and no paint/layout/
 *       input/content event happened for {@code quiet} ms.</li>
 *   <li>{@code POST /run} - execute a {@code ua.wildwinner.cyankitty.swtbot.client.Scenario} sent as the body; answers
 *       the per-step report.</li>
 *   <li>{@code GET  /lag} - freezes recorded by {@link UiThreadWatchdog} with the stack of whoever
 *       held the UI thread; {@code ?reset} drains the buffer, {@code ?threshold=N} re-tunes the
 *       stall threshold live.</li>
 * </ul>
 *
 * <p>Every tree-index endpoint accepts {@code &guard=SimpleClassName}: if the control at that index
 * is of another class the tree changed since it was read, and the request fails with
 * {@code stale index} instead of acting on the wrong widget.
 *
 * <p>Every response ends with its own measurement - {@code -- ms total=N} - so driving an operation
 * through the bridge measures it at the same time.
 */
public class SwtBotControlServer {

    private static final Logger log = LoggerFactory.getLogger(SwtBotControlServer.class);

    public static final String ENABLE_FLAG = "swtbot.control";
    private static final String ENABLE_ENV = "SWTBOT_CONTROL";
    private static final String PORT_ENV = "SWTBOT_CONTROL_PORT";
    private static final int DEFAULT_PORT = 7077;
    /** Max time a request waits for the UI thread before giving up - so a busy/blocked UI thread
     *  (modal dialog, nested event loop) returns a 500 instead of hanging the whole bridge forever. */
    private static final long UI_TIMEOUT_MS = 30_000; // a dialog opened by the request ends the wait early - see runUi
    private static final int GWL_ID = -12;
    /** Win32 id of the UI thread, to find its native message boxes without going through it. */
    private volatile int uiThreadId;
    /** Rows/items listed per Table/Tree/Combo/List in the tsv dump. */
    private static final int TSV_ITEMS = 200;
    /** Query-map key under which a POST body reaches the handler (a real query key can't contain a space). */
    private static final String BODY = " body";
    private static final char ITEM_SEPARATOR = '\u001F';

    private final Display display;
    private final UiThreadWatchdog watchdog;
    private HttpServer server;
    private ExecutorService requests;
    private int port;
    /** Above this a request is slow and a UI-thread pause is a stall; re-tuned by {@code /lag?threshold=N}. */
    private volatile long lagThresholdMs = 200;

    /**
     * Events that mean the UI is doing something - painting, laying out, reacting to input, changing
     * content. Pointer moves/hover are left out: the user's mouse over the window is not app activity.
     */
    private static final Map<Integer, String> ACTIVITY_EVENTS = new HashMap<>();

    static {
        int[] types = {SWT.Paint, SWT.Resize, SWT.Move, SWT.Show, SWT.Hide, SWT.Dispose, SWT.Selection,
                SWT.DefaultSelection, SWT.Modify, SWT.Verify, SWT.KeyDown, SWT.KeyUp, SWT.MouseDown,
                SWT.MouseUp, SWT.FocusIn, SWT.FocusOut, SWT.Activate, SWT.Deactivate, SWT.Close,
                SWT.Expand, SWT.Collapse, SWT.SetData};
        String[] names = {"Paint", "Resize", "Move", "Show", "Hide", "Dispose", "Selection",
                "DefaultSelection", "Modify", "Verify", "KeyDown", "KeyUp", "MouseDown",
                "MouseUp", "FocusIn", "FocusOut", "Activate", "Deactivate", "Close",
                "Expand", "Collapse", "SetData"};
        for (int i = 0; i < types.length; i++) {
            ACTIVITY_EVENTS.put(types[i], names[i]);
        }
    }

    private volatile long lastActivityNanos = System.nanoTime();
    private volatile int lastActivity;
    private final Listener activity = e -> {
        lastActivityNanos = System.nanoTime();
        lastActivity = e.type;
    };

    public SwtBotControlServer(Display display) {
        this.display = display;
        this.watchdog = new UiThreadWatchdog(display, () -> lagThresholdMs);
    }

    /** @return true when {@code swtbot.control} is set (system property or {@code SWTBOT_CONTROL} env). */
    public static boolean isEnabled() {
        return "true".equalsIgnoreCase(System.getProperty(ENABLE_FLAG))
                || "true".equalsIgnoreCase(System.getenv(ENABLE_ENV));
    }

    /**
     * Bridge port, in priority order: {@code -Dswtbot.control.port}, then {@code SWTBOT_CONTROL_PORT}
     * env, then {@link #DEFAULT_PORT}. The env form lets each instance in a multi-terminal run bind a
     * distinct port without per-instance system-property plumbing
     * ({@code SWTBOT_CONTROL=true SWTBOT_CONTROL_PORT=7078 ...}).
     */
    private static int resolvePort() {
        Integer sys = Integer.getInteger(ENABLE_FLAG + ".port");
        if (sys != null) {
            return sys;
        }
        String env = System.getenv(PORT_ENV);
        if (env != null && !env.trim().isEmpty()) {
            try {
                return Integer.parseInt(env.trim());
            } catch (NumberFormatException e) {
                log.warn("Invalid " + PORT_ENV + "=" + env + ", using default " + DEFAULT_PORT);
            }
        }
        return DEFAULT_PORT;
    }

    public void start() {
        port = resolvePort();
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
            server.createContext("/info", wrap(this::info));
            server.createContext("/widgets", wrap(this::widgets));
            server.createContext("/shells", wrap(this::shells));
            server.createContext("/activate-shell", wrap(this::activateShell));
            server.createContext("/fill-screen", wrap(this::fillScreen));
            server.createContext("/click", wrap(this::click));
            server.createContext("/key", wrap(this::key));
            server.createContext("/combo", wrap(this::combo));
            server.createContext("/text", wrap(this::text));
            server.createContext("/click-control", wrap(this::clickControl));
            server.createContext("/clickAt", wrap(this::clickAt));
            server.createContext("/native-click", wrap(this::nativeClick));
            server.createContext("/select", wrap(this::selectByIndex));
            server.createContext("/screenshot", wrap(this::screenshot));
            server.createContext("/scroll", wrap(this::scroll));
            server.createContext("/lag", wrap(this::lag));
            server.createContext("/run", wrap(this::run));
            server.createContext("/idle", wrap(this::idle));
            server.createContext("/message-box", wrap(this::messageBox));
            // Small pool (not single-thread): a slow/blocked request must not head-of-line-block
            // diagnostics like /shells and /widgets. UI access is still serialized on the UI thread.
            // A /run holds one thread while its steps call back into the others.
            requests = Executors.newFixedThreadPool(4);
            server.setExecutor(requests);
            server.start();
            watchdog.start();
            // not runUi: start() may run before the event loop does, and the filters can wait for it
            display.asyncExec(() -> {
                uiThreadId = OS.GetCurrentThreadId();
                ACTIVITY_EVENTS.keySet().forEach(type -> display.addFilter(type, activity));
            });
            log.info("SWTBot control bridge listening on http://127.0.0.1:" + port
                    + " (swtbot.control enabled). DO NOT enable in production.");
        } catch (IOException e) {
            log.error("SWTBot control bridge failed to start on port " + port, e);
        }
    }

    public void stop() {
        watchdog.stop();
        if (!display.isDisposed()) {
            display.asyncExec(() -> ACTIVITY_EVENTS.keySet().forEach(type -> display.removeFilter(type, activity)));
        }
        if (server != null) {
            server.stop(0);
            requests.shutdownNow(); // its threads would keep the closed program alive
        }
    }

    // ---- handlers -------------------------------------------------------------------------------

    private String widgets(Map<String, String> q) {
        boolean tsv = "tsv".equals(q.get("format"));
        StringBuilder sb = new StringBuilder();
        runUi(() -> {
            AtomicInteger counter = new AtomicInteger();
            Shell active = display.getActiveShell();
            Shell[] shells = display.getShells();
            for (int s = 0; s < shells.length; s++) {
                if (tsv) {
                    dumpTsv(shells[s], s, 0, sb, counter);
                } else {
                    sb.append("SHELL \"").append(nz(shells[s].getText())).append('"')
                            .append(shells[s] == active ? " (active)" : "").append('\n');
                    dumpTree(shells[s], 1, sb, counter);
                }
            }
        });
        return sb.toString();
    }

    private String shells(Map<String, String> q) {
        StringBuilder sb = new StringBuilder();
        runUi(() -> {
            Shell active = display.getActiveShell();
            for (Shell shell : display.getShells()) {
                sb.append(shell == active ? "* " : "  ").append('"').append(nz(shell.getText())).append("\"\n");
            }
        });
        return sb.toString();
    }

    /**
     * Identity of this bridge/instance - so a multi-terminal driver can tell terminals apart:
     * bound {@code port}, JVM {@code pid@host}, and the active shell title (rough "what's on screen").
     */
    private String info(Map<String, String> q) {
        StringBuilder sb = new StringBuilder();
        sb.append("port=").append(port).append('\n');
        sb.append("jvm=").append(ManagementFactory.getRuntimeMXBean().getName()).append('\n');
        runUi(() -> {
            Shell active = display.getActiveShell();
            sb.append("activeShell=\"").append(active == null ? "" : nz(active.getText())).append("\"\n");
            sb.append("shells=").append(display.getShells().length).append('\n');
        });
        return sb.toString();
    }

    /**
     * Freezes recorded by {@link UiThreadWatchdog}, newest last. Reads only the watchdog's buffer and
     * never touches the UI thread: it has to answer precisely when the UI is stuck, which is the
     * moment a UI-touching endpoint would time out. Measure one operation as {@code /lag?reset} ->
     * run it -> {@code /lag}.
     */
    private String lag(Map<String, String> q) {
        if (q.containsKey("threshold")) {
            lagThresholdMs = parseInt(q.get("threshold"));
        }
        StringBuilder sb = new StringBuilder("lagThresholdMs=").append(lagThresholdMs).append('\n');
        for (UiThreadWatchdog.Stall stall : watchdog.snapshot()) {
            sb.append(stall.describe()).append('\n');
        }
        if (q.containsKey("reset")) {
            watchdog.reset();
            sb.append("-- buffer reset\n");
        }
        return sb.toString();
    }

    /**
     * Executes a {@link Scenario}: a file ({@code /run?path=D:/.../smoke/login-logout.scn}, its
     * {@code include}s resolve next to it), or a script sent as the POST body ({@code curl
     * --data-binary @x.scn localhost:7077/run}) or {@code ?script=}, whose relative includes resolve
     * against {@code &dir=}. The steps call this bridge back over loopback, so a scenario behaves exactly
     * like the same steps sent from a test. Answers the step report; a failed step makes it a 500.
     */
    private String run(Map<String, String> q) {
        SwtPage page = SwtPage.connect("http://127.0.0.1:" + port);
        Scenario.Result result;
        if (q.containsKey("path")) {
            result = Scenario.runFile(page, Paths.get(q.get("path")));
        } else {
            String script = q.containsKey(BODY) && !q.get(BODY).trim().isEmpty() ? q.get(BODY) : require(q, "script");
            result = Scenario.run(page, script, q.containsKey("dir") ? Paths.get(q.get("dir")) : null);
        }
        if (!result.passed()) {
            throw new IllegalStateException(result.report());
        }
        return result.report();
    }

    /**
     * Waits until the UI is idle: the UI thread answers and no {@link #ACTIVITY_EVENTS activity
     * event} has been dispatched for {@code quiet} ms; fails after {@code timeout} ms naming the last
     * event. {@code /idle?quiet=300&timeout=5000}. Sees only the UI thread: a background thread still
     * loading data that it will post later looks idle - wait for its result with a locator instead.
     */
    private String idle(Map<String, String> q) throws InterruptedException {
        long quietMs = Long.parseLong(require(q, "quiet"));
        long timeoutMs = Long.parseLong(require(q, "timeout"));
        long started = System.nanoTime();
        while (true) {
            runUi(() -> {
                // reaching the UI thread at all means it is not busy
            });
            long sinceMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - lastActivityNanos);
            if (sinceMs >= quietMs) {
                return "idle: no UI activity for " + sinceMs + "ms";
            }
            if (TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started) > timeoutMs) {
                throw new IllegalStateException("UI not idle within " + timeoutMs + "ms: last "
                        + ACTIVITY_EVENTS.get(lastActivity) + " " + sinceMs + "ms ago");
            }
            Thread.sleep(Math.min(quietMs - sinceMs, 50));
        }
    }

    private String activateShell(Map<String, String> q) {
        String title = require(q, "title");
        new SWTBot().shell(title).activate();
        return "activated: " + title;
    }

    /** Stretch a shell over the primary monitor's work area without activating it (no focus taken from the user). */
    private String fillScreen(Map<String, String> q) {
        String title = require(q, "title");
        AtomicReference<String> result = new AtomicReference<>();
        runUi(() -> {
            Shell shell = Arrays.stream(display.getShells()).filter(s -> title.equals(s.getText()) && s.isVisible())
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("no visible shell \"" + title + "\""));
            shell.setBounds(display.getPrimaryMonitor().getClientArea());
            result.set("filled: " + title + " " + shell.getBounds());
        });
        return result.get();
    }

    private String click(Map<String, String> q) {
        SWTBot bot = new SWTBot();
        if (q.containsKey("index")) {
            int index = parseInt(q.get("index"));
            bot.button(index).click();
            return "clicked button index: " + index;
        }
        String text = require(q, "text");
        bot.button(text).click();
        return "clicked: " + text;
    }

    /**
     * Press a key. {@code /key?tree=N&value=ENTER} posts KeyDown/KeyUp to the control at tree index N
     * (ENTER also fires {@code DefaultSelection}, as a native Enter in a single-line field does), so a
     * form whose submit is wired to a KeyListener can be driven. Without {@code tree} the event goes
     * to the focus control (or the active shell): F1..F12 drive this app's commands through the
     * Display's key filters, and {@code &mask=CTRL+ALT} carries the modifiers of a combo binding.
     *
     * <p>Posted events never touch SWTBot's {@code Keystrokes}, which loads a keyboard layout derived
     * from the OS locale and dies permanently on RU_RU. The legacy {@code /key?index=N} (SWTBot text
     * numbering) still goes through it.
     */
    private String key(Map<String, String> q) {
        String name = q.getOrDefault("value", "ENTER").toUpperCase();
        if (q.containsKey("tree") || isFunctionKey(name)) {
            int[] key = keyCode(name);
            int stateMask = parseMask(q.get("mask"));
            AtomicReference<String> res = new AtomicReference<>();
            runUi(() -> {
                Control target = q.containsKey("tree")
                        ? byTreeIndex(parseInt(q.get("tree")), q.get("guard"))
                        : display.getFocusControl();
                if (target == null) {
                    target = display.getActiveShell();
                }
                if (target == null) {
                    throw new IllegalStateException("no control to receive key");
                }
                if (q.containsKey("tree")) {
                    target.setFocus();
                }
                postKey(target, SWT.KeyDown, key[0], (char) key[1], stateMask);
                if (key[0] == SWT.CR) {
                    fireSelection(target, null, SWT.DefaultSelection);
                }
                if (key[0] == SWT.ESC) {
                    // a native Esc is a traversal too, offered up the parent chain until one takes
                    // it — that is how it reaches the shell and closes dialogs and child shells
                    for (Control c = target; c != null && !c.traverse(SWT.TRAVERSE_ESCAPE); c = c.getParent()) {
                        // keep climbing
                    }
                }
                postKey(target, SWT.KeyUp, key[0], (char) key[1], stateMask);
                res.set("key pressed: " + (stateMask == 0 ? "" : q.get("mask").toUpperCase() + "+") + name
                        + " on " + describe(target));
            });
            return res.get();
        }
        SWTBotText field = new SWTBot().text(parseInt(q.getOrDefault("index", "0")));
        switch (name) {
            case "ENTER":
            case "CR":
                field.pressShortcut(Keystrokes.CR);
                break;
            case "LF":
                field.pressShortcut(Keystrokes.LF);
                break;
            case "TAB":
                field.pressShortcut(Keystrokes.TAB);
                break;
            default:
                throw new IllegalArgumentException("unsupported key: " + name);
        }
        return "key pressed: " + name;
    }

    private static boolean isFunctionKey(String name) {
        return name.matches("F([1-9]|1[0-2])");
    }

    /** {keyCode, character} of a key name. */
    private static int[] keyCode(String name) {
        if (isFunctionKey(name)) {
            return new int[]{SWT.F1 + parseInt(name.substring(1)) - 1, 0};
        }
        switch (name) {
            case "ENTER":
            case "CR":
                return new int[]{SWT.CR, SWT.CR};
            case "TAB":
                return new int[]{SWT.TAB, SWT.TAB};
            case "ESC":
            case "ESCAPE":
                return new int[]{SWT.ESC, SWT.ESC};
            default:
                throw new IllegalArgumentException("unsupported key: " + name);
        }
    }

    private void postKey(Control control, int eventType, int keyCode, char character, int stateMask) {
        Event e = new Event();
        e.widget = control;
        e.keyCode = keyCode;
        e.character = character;
        e.stateMask = stateMask;
        control.notifyListeners(eventType, e);
    }

    /** Parses a modifier list like {@code CTRL+ALT} / {@code SHIFT} into an SWT stateMask; empty -> 0. */
    private static int parseMask(String mask) {
        if (mask == null || mask.isEmpty()) {
            return 0;
        }
        int stateMask = 0;
        for (String part : mask.toUpperCase().split("\\+")) {
            switch (part.trim()) {
                case "CTRL":
                case "CONTROL":
                    stateMask |= SWT.CTRL;
                    break;
                case "ALT":
                    stateMask |= SWT.ALT;
                    break;
                case "SHIFT":
                    stateMask |= SWT.SHIFT;
                    break;
                default:
                    throw new IllegalArgumentException("unknown modifier: " + part);
            }
        }
        return stateMask;
    }

    private String combo(Map<String, String> q) {
        String value = require(q, "value");
        if (q.containsKey("tree")) {
            runUi(() -> selectComboItem(asCombo(byTreeIndex(parseInt(q.get("tree")), q.get("guard"))), value));
            return "combo #" + q.get("tree") + " set: " + value;
        }
        SWTBot bot = new SWTBot();
        SWTBotCombo box;
        if (q.containsKey("label")) {
            box = bot.comboBoxWithLabel(q.get("label"));
        } else {
            box = bot.comboBox(parseInt(q.getOrDefault("index", "0")));
        }
        box.setSelection(value);
        return "combo set: " + value;
    }

    private String text(Map<String, String> q) {
        String value = require(q, "value");
        // index and tree both mean the /widgets tree index, same space as /select - the reliable one.
        // bot=N is the escape hatch to SWTBot's own text-only numbering (shifts as a scrolled form
        // reveals/hides fields); kept for parity but avoid it.
        if (q.containsKey("bot")) {
            SWTBotText field = new SWTBot().text(parseInt(q.get("bot")));
            field.setText(value);
            return "text set (SWTBot #" + q.get("bot") + "): " + value;
        }
        int index = parseInt(q.containsKey("tree") ? q.get("tree") : require(q, "index"));
        runUi(() -> {
            Control control = byTreeIndex(index, q.get("guard"));
            if (!(control instanceof Text)) {
                throw new IllegalArgumentException("#" + index + " is not a Text but " + describe(control));
            }
            ((Text) control).setText(value);
        });
        return "text set on #" + index + ": " + value;
    }

    /**
     * Click a point inside a control found by its class simple name - for canvas widgets that paint
     * their own content (e.g. a floor plan) and expose no child SWT widgets for the finder.
     * {@code /click-control?type=Canvas} clicks a random point inside the first matching control;
     * pass {@code nth=N} to pick a later one (0-based, active shell first), and {@code x}/{@code y}
     * (relative to the control) to target a specific point. Posts typed MouseDown+MouseUp so the
     * control's MouseListener fires.
     */
    private String clickControl(Map<String, String> q) {
        String type = require(q, "type");
        AtomicReference<String> result = new AtomicReference<>();
        runUi(() -> {
            Control target = findByType(type, parseInt(q.getOrDefault("nth", "0")));
            if (target == null) {
                throw new IllegalArgumentException("control not found: " + type);
            }
            Rectangle b = target.getBounds();
            Random rnd = new Random();
            int x = q.containsKey("x") ? parseInt(q.get("x"))
                    : 5 + rnd.nextInt(Math.max(1, b.width - 10));
            int y = q.containsKey("y") ? parseInt(q.get("y"))
                    : 5 + rnd.nextInt(Math.max(1, b.height - 10));
            target.setFocus();
            postMouse(target, SWT.MouseMove, x, y, 0);
            postMouse(target, SWT.MouseDown, x, y, 1);
            postMouse(target, SWT.MouseUp, x, y, 1);
            result.set("clicked " + type + " at (" + x + "," + y + ") within " + b.width + "x" + b.height);
        });
        return result.get();
    }

    /**
     * Click an absolute point in the active shell: {@code /clickAt?x=120&y=340}. Coordinates are
     * relative to the active shell's client area; resolves the topmost control under that point and
     * posts typed MouseDown+MouseUp with control-local coordinates.
     */
    private String clickAt(Map<String, String> q) {
        int sx = parseInt(require(q, "x"));
        int sy = parseInt(require(q, "y"));
        AtomicReference<String> result = new AtomicReference<>();
        runUi(() -> {
            Shell shell = display.getActiveShell();
            if (shell == null) {
                Shell[] all = display.getShells();
                shell = all.length > 0 ? all[all.length - 1] : null;
            }
            if (shell == null) {
                throw new IllegalStateException("no shell to click");
            }
            Point disp = shell.toDisplay(sx, sy);
            Control target = controlAt(shell, disp);
            if (target == null) {
                target = shell;
            }
            Point local = target.toControl(disp);
            String web = clickInWebView(target, disp);
            if (web != null) {
                result.set("clicked shell(" + sx + "," + sy + ") -> " + web);
                return;
            }
            target.setFocus();
            postMouse(target, SWT.MouseMove, local.x, local.y, 0);
            postMouse(target, SWT.MouseDown, local.x, local.y, 1);
            postMouse(target, SWT.MouseUp, local.x, local.y, 1);
            result.set("clicked shell(" + sx + "," + sy + ") -> " + target.getClass().getSimpleName()
                    + " local(" + local.x + "," + local.y + ")");
        });
        return result.get();
    }

    /**
     * A real OS click on the control at a tree index: {@code /native-click?index=N} (centre, or
     * {@code &x=&y=} relative to the control). Goes through {@link Display#post} - the OS input queue -
     * so native widgets react as to a mouse: a Button presses and fires its own Selection, a check box
     * toggles, a Combo drops down. Needs the control really on screen and on top: when another window
     * covers it the request fails before pressing. It moves the user's real mouse cursor.
     */
    private String nativeClick(Map<String, String> q) {
        int index = parseInt(require(q, "index"));
        AtomicReference<Point> point = new AtomicReference<>();
        AtomicReference<String> target = new AtomicReference<>();
        AtomicReference<Control> control = new AtomicReference<>();
        runUi(() -> {
            Control c = byTreeIndex(index, q.get("guard"));
            Point size = c.getSize();
            point.set(c.toDisplay(q.containsKey("x") ? parseInt(q.get("x")) : size.x / 2,
                    q.containsKey("y") ? parseInt(q.get("y")) : size.y / 2));
            target.set(describe(c));
            control.set(c);
        });
        // Display.post is thread-safe; posting from here lets the UI thread process the input as it comes.
        postOs(SWT.MouseMove, point.get(), 0);
        // OS input lands on whatever window is on top at that point - another app's window if it
        // covers ours. Press only when the cursor is over this very control (getCursorControl does the
        // WindowFromPoint and answers null for a foreign window); a bare mouse move harms nothing.
        AtomicReference<Control> under = new AtomicReference<>();
        runUi(() -> under.set(display.getCursorControl()));
        if (under.get() != control.get()) {
            throw new IllegalStateException("not clicking: #" + index + " is covered at " + point.get()
                    + " (under the cursor: " + (under.get() == null ? "another application's window"
                    : describe(under.get())) + ")");
        }
        postOs(SWT.MouseDown, point.get(), 1);
        postOs(SWT.MouseUp, point.get(), 1);
        runUi(() -> { // drain: the click has been dispatched once the UI thread gets here
        });
        return "native click at " + point.get() + " on #" + index + " " + target.get();
    }

    /**
     * A webview (a control with {@code execute(String)} JS, e.g. WebViewComposite) gets no SWT mouse
     * events: the page clicks the element under the point itself. Null when no webview is there.
     */
    private String clickInWebView(Control target, Point disp) {
        for (Control c = target; c != null; c = c.getParent()) {
            Method execute;
            try {
                execute = c.getClass().getMethod("execute", String.class);
            } catch (NoSuchMethodException e) {
                continue;
            }
            Point local = c.toControl(disp);
            try {
                execute.invoke(c, "var el = document.elementFromPoint(" + local.x + ", " + local.y + "); if (el) el.click();");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("cannot click in " + describe(c), e);
            }
            return c.getClass().getSimpleName() + " page(" + local.x + "," + local.y + ")";
        }
        return null;
    }

    private void postOs(int type, Point at, int button) {
        Event e = new Event();
        e.type = type;
        e.x = at.x;
        e.y = at.y;
        e.button = button;
        if (!display.post(e)) {
            throw new IllegalStateException("OS refused synthetic input (locked or no interactive desktop?)");
        }
    }

    /** Topmost visible control under a display-coordinate point, searched depth-first. */
    private Control controlAt(Control control, Point disp) {
        if (!control.isVisible()) {
            return null;
        }
        Point local = control.toControl(disp);
        Point size = control.getSize();
        if (local.x < 0 || local.y < 0 || local.x >= size.x || local.y >= size.y) {
            return null;
        }
        if (control instanceof Composite) {
            Control[] children = ((Composite) control).getChildren();
            for (int i = children.length - 1; i >= 0; i--) {
                Control hit = controlAt(children[i], disp);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return control;
    }

    private void postMouse(Control control, int eventType, int x, int y, int count) {
        Event e = new Event();
        e.widget = control;
        e.button = 1;
        e.x = x;
        e.y = y;
        e.count = count;
        control.notifyListeners(eventType, e);
    }

    /**
     * The {@code nth} (0-based) visible control of that class, active shell first so a click lands on
     * the frontmost dialog rather than one stacked behind it, then the remaining shells in tree order.
     */
    private Control findByType(String simpleName, int nth) {
        List<Control> matches = new ArrayList<>();
        Shell active = display.getActiveShell();
        if (active != null) {
            collectByType(active, simpleName, matches);
        }
        for (Shell shell : display.getShells()) {
            if (shell != active) {
                collectByType(shell, simpleName, matches);
            }
        }
        return nth < matches.size() ? matches.get(nth) : null;
    }

    private void collectByType(Control control, String simpleName, List<Control> matches) {
        if (control.getClass().getSimpleName().equalsIgnoreCase(simpleName)
                && control.isVisible() && control.isEnabled()) {
            matches.add(control);
        }
        if (control instanceof Composite) {
            for (Control child : ((Composite) control).getChildren()) {
                collectByType(child, simpleName, matches);
            }
        }
    }

    private String screenshot(Map<String, String> q) {
        String path = q.getOrDefault("path", System.getProperty("java.io.tmpdir") + "/swtbot.png");
        File out = new File(path);
        File parent = out.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IllegalStateException("cannot create directory for screenshot: " + parent);
        }
        if (Boolean.parseBoolean(q.get("copyArea"))) {
            return screenCopy(path);
        }
        AtomicReference<String> captured = new AtomicReference<>("");
        runUi(() -> {
            // in the background there is no active shell (or a hidden splash is): take the last opened visible one,
            // i.e. a dialog over the main window
            Shell shell = display.getActiveShell();
            if (shell == null || !shell.isVisible()) {
                shell = null;
                for (Shell s : display.getShells()) {
                    if (s.isVisible() && !s.getMinimized()) {
                        shell = s;
                    }
                }
            }
            if (q.containsKey("crop")) {
                shell = byTreeIndex(Integer.parseInt(q.get("crop")), null).getShell(); // a popup is never the active one
            }
            if (shell == null) {
                throw new IllegalStateException("no visible shell to capture");
            }
            // print renders a control itself, so it works while other windows cover the app (copyArea copied the
            // screen). Shell.print is a no-op on win32, so the client area is composed from the shell's children.
            Rectangle area = shell.getClientArea();
            Image image = new Image(display, area.width, area.height);
            GC gc = new GC(image);
            try {
                gc.setBackground(shell.getBackground());
                gc.fillRectangle(0, 0, area.width, area.height);
                for (Control child : shell.getChildren()) {
                    if (!child.isVisible()) {
                        continue;
                    }
                    Rectangle b = child.getBounds();
                    if (b.width <= 0 || b.height <= 0) {
                        continue;
                    }
                    Image part = new Image(display, b.width, b.height);
                    GC partGc = new GC(part);
                    try {
                        child.print(partGc);
                    } finally {
                        partGc.dispose();
                    }
                    gc.drawImage(part, b.x, b.y);
                    part.dispose();
                }
                // &mark=N[,N...]: outline controls (a label being explained) in red
                if (q.containsKey("mark")) {
                    gc.setForeground(display.getSystemColor(SWT.COLOR_RED));
                    gc.setLineWidth(3);
                    for (String index : q.get("mark").split(",")) {
                        Rectangle r = inShell(shell, byTreeIndex(Integer.parseInt(index.trim()), null));
                        gc.drawRoundRectangle(r.x - 4, r.y - 3, r.width + 8, r.height + 6, 8, 8);
                    }
                }
            } finally {
                gc.dispose();
            }
            captured.set(shell.getText());
            ImageData data = image.getImageData();
            // &crop=N: only that control (one card) with a small margin
            if (q.containsKey("crop")) {
                Rectangle r = inShell(shell, byTreeIndex(Integer.parseInt(q.get("crop")), null));
                int pad = 8;
                Rectangle c = new Rectangle(r.x - pad, r.y - pad, r.width + 2 * pad, r.height + 2 * pad)
                        .intersection(new Rectangle(0, 0, area.width, area.height));
                Image cropped = new Image(display, c.width, c.height);
                GC cropGc = new GC(cropped);
                cropGc.drawImage(image, c.x, c.y, c.width, c.height, 0, 0, c.width, c.height);
                cropGc.dispose();
                data = cropped.getImageData();
                cropped.dispose();
            }
            ImageLoader loader = new ImageLoader();
            loader.data = new ImageData[]{data};
            loader.save(path, SWT.IMAGE_PNG);
            image.dispose();
        });
        return "saved: " + path + " (shell \"" + captured.get() + "\")";
    }

    /**
     * The screen under the app's visible shells, with a margin, as it really is: unlike {@code print}
     * it shows where popups sit relative to the main window and what a webview drew, and whatever covers them.
     */
    private String screenCopy(String path) {
        AtomicReference<String> area = new AtomicReference<>();
        runUi(() -> {
            Rectangle union = null;
            for (Shell s : display.getShells()) {
                if (s.isVisible() && !s.getMinimized()) {
                    union = union == null ? s.getBounds() : union.union(s.getBounds());
                }
            }
            if (union == null) {
                throw new IllegalStateException("no visible shell to capture");
            }
            int pad = 40;
            Rectangle r = new Rectangle(union.x - pad, union.y - pad, union.width + 2 * pad, union.height + 2 * pad)
                    .intersection(display.getBounds());
            Image image = new Image(display, r.width, r.height);
            GC gc = new GC(display);
            try {
                gc.copyArea(image, r.x, r.y);
            } finally {
                gc.dispose();
            }
            ImageLoader loader = new ImageLoader();
            loader.data = new ImageData[]{image.getImageData()};
            loader.save(path, SWT.IMAGE_PNG);
            image.dispose();
            area.set(r.toString());
        });
        return "saved: " + path + " (screen " + area.get() + ")";
    }

    /**
     * Fire {@code SWT.Selection} on the control at the given {@code /widgets} index ({@code #N}),
     * using the same depth-first order as {@code /widgets}. Lets you read the data-annotated tree,
     * find a leaf (e.g. {@code data=MenuItem#908285 "Кава"}) and trigger it directly - bypassing the
     * mouse-geometry checks (same mechanism the app uses, e.g. {@code SgButtonMenu.selectFirstSg}).
     */
    private String selectByIndex(Map<String, String> q) {
        int index = parseInt(require(q, "index"));
        AtomicReference<String> result = new AtomicReference<>();
        runUi(() -> {
            Control control = byTreeIndex(index, q.get("guard"));

            if (control instanceof Table && q.containsKey("item") && !q.containsKey("row")) {
                Table table = (Table) control;
                String text = q.get("item");
                TableItem[] items = table.getItems();
                for (int i = 0; i < items.length && !q.containsKey("row"); i++) {
                    if (text.equals(items[i].getText())) {
                        q.put("row", String.valueOf(i));
                    }
                }
                if (!q.containsKey("row")) {
                    throw new IllegalArgumentException("no row \"" + text + "\" in Table #" + index);
                }
            }

            // ToolBar item by text or tooltip: JFace actions with an icon show only the tooltip
            if (control instanceof ToolBar && q.containsKey("item")) {
                String text = q.get("item");
                ToolItem item = Arrays.stream(((ToolBar) control).getItems())
                        .filter(i -> text.equals(i.getText()) || text.equals(i.getToolTipText()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("no tool item \"" + text + "\" in ToolBar #" + index));
                if (!item.isEnabled()) {
                    throw new IllegalStateException("tool item \"" + text + "\" is disabled");
                }
                result.set("selected tool item \"" + text + "\" of ToolBar #" + index);
                Event e = new Event();
                e.widget = item;
                item.notifyListeners(SWT.Selection, e);
                return;
            }

            // Table row selection: /select?index=N&row=M picks an item in a list (e.g. an order
            // list) and fires its SelectionListener. Add &open to also fire DefaultSelection, which
            // is what opens the row in lists wired to double-click / Enter.
            if (control instanceof Table && q.containsKey("row")) {
                Table table = (Table) control;
                int row = parseInt(q.get("row"));
                if (row < 0 || row >= table.getItemCount()) {
                    throw new IllegalArgumentException("row out of range: " + row + " (0.." + (table.getItemCount() - 1) + ")");
                }
                TableItem item = table.getItem(row);
                table.setFocus();
                table.setSelection(row);
                result.set("selected row " + row + " (\"" + nz(item.getText()) + "\") of Table #" + index
                        + (q.containsKey("open") ? " (opened)" : ""));
                fireSelection(table, item, SWT.Selection); // selects + drives any JFace viewer selectionChanged
                if (q.containsKey("open") && !item.isDisposed()) {
                    // Two open styles: lists wired to a MouseListener (open on mouseDown of an
                    // already-selected row) need a real mouse event at the
                    // row; lists wired to Enter/double-click respond to DefaultSelection. Do both so
                    // either kind opens.
                    openItem(table, item, item.getBounds());
                }
                return;
            }

            // Tree row selection: /select?index=N&row=M picks a TOP-LEVEL TreeItem (M is an index
            // into tree.getItems(), NOT a flattened row count across expanded children - the /widgets
            // dump's "rows=N" counts nested children too, so M must be counted among root items only).
            // Nested-child selection is not supported (ceiling: add a &path=parentIdx,childIdx,...
            // scheme if a test ever needs to select inside an expanded group).
            if (control instanceof Tree && q.containsKey("row")) {
                Tree tree = (Tree) control;
                int row = parseInt(q.get("row"));
                TreeItem[] items = tree.getItems();
                if (row < 0 || row >= items.length) {
                    throw new IllegalArgumentException("row out of range: " + row + " (0.." + (items.length - 1) + ")");
                }
                TreeItem item = items[row];
                tree.setFocus();
                tree.setSelection(item);
                result.set("selected top-level row " + row + " (\"" + nz(item.getText()) + "\") of Tree #" + index
                        + (q.containsKey("open") ? " (opened)" : ""));
                fireSelection(tree, item, SWT.Selection);
                if (q.containsKey("open") && !item.isDisposed()) {
                    openItem(tree, item, item.getBounds());
                }
                return;
            }

            // List selection: /select?index=N&item=Text selects a native org.eclipse.swt.widgets.List
            // item by exact text match (List has no ComboViewer-style value decoding, items ARE the
            // display text), then fires SWT.Selection. Needed for transfer-list UIs (e.g. RouteDialog's
            // available/linked route points) where a plain fireSelection leaves List.getSelection()
            // empty, so a paired "move" button's handler sees nothing selected.
            if (control instanceof org.eclipse.swt.widgets.List && q.containsKey("item")) {
                org.eclipse.swt.widgets.List list = (org.eclipse.swt.widgets.List) control;
                String itemText = q.get("item");
                if (list.indexOf(itemText) < 0) {
                    throw new IllegalArgumentException("list item not found: \"" + itemText + "\" in "
                            + Arrays.toString(list.getItems()));
                }
                list.setFocus();
                list.setSelection(new String[]{itemText});
                fireSelection(list, null, SWT.Selection);
                result.set("selected list #" + index + " item \"" + itemText + "\"");
                return;
            }

            // Combo selection: /select?index=N&value=Text (or &item=M) selects the item, sets the
            // combo's state, THEN fires SWT.Selection so a JFace ComboViewer's selectionChanged runs.
            // A bare fireSelection would leave the combo on its old index (the "synthetic select does
            // not change combo state" gap) - the select() before the notify is what fixes it.
            if (control instanceof Combo && (q.containsKey("value") || q.containsKey("item"))) {
                Combo combo = (Combo) control;
                if (q.containsKey("value")) {
                    selectComboItem(combo, q.get("value"));
                } else {
                    int item = parseInt(q.get("item"));
                    if (item < 0 || item >= combo.getItemCount()) {
                        throw new IllegalArgumentException("combo item out of range: " + item + " (0.."
                                + (combo.getItemCount() - 1) + ")");
                    }
                    selectComboItem(combo, combo.getItem(item));
                }
                result.set("selected combo #" + index + " = \"" + nz(combo.getText()) + "\"");
                return;
            }

            // &tap: a mouse click at the control's centre, for widgets that react to taps, not Selection
            if (q.containsKey("tap")) {
                Point size = control.getSize();
                result.set("tapped #" + index + " " + describe(control));
                if (clickInWebView(control, control.toDisplay(size.x / 2, size.y / 2)) != null) {
                    return;
                }
                postMouse(control, SWT.MouseDown, size.x / 2, size.y / 2, 1);
                postMouse(control, SWT.MouseUp, size.x / 2, size.y / 2, 1);
                return;
            }

            // &menu: a context-menu request (right click / long press), e.g. a card's long tap
            if (q.containsKey("menu")) {
                result.set("menu on #" + index + " " + describe(control));
                Point size = control.getSize();
                // a right click starts with a button-3 press, which apps use to reset their tap state
                Event down = new Event();
                down.button = 3;
                down.x = size.x / 2;
                down.y = size.y / 2;
                control.notifyListeners(SWT.MouseDown, down);
                Event event = new Event();
                Point centre = control.toDisplay(size.x / 2, size.y / 2);
                event.x = centre.x;
                event.y = centre.y;
                control.notifyListeners(SWT.MenuDetect, event);
                return;
            }

            // a check/radio button flips its state on a real click; a bare Selection would leave it as is
            if (control instanceof Button && (control.getStyle() & (SWT.CHECK | SWT.RADIO)) != 0) {
                Button button = (Button) control;
                button.setSelection((control.getStyle() & SWT.RADIO) != 0 || !button.getSelection());
            }
            // described before firing: the handler may dispose the control (e.g. a pane switch)
            String data = describeData(control.getData());
            result.set("selection fired on #" + index + " " + describe(control)
                    + (data != null ? "  " + data : ""));
            control.setFocus();
            fireSelection(control, null, SWT.Selection);
        });
        return result.get();
    }

    private void openItem(Control owner, Widget item, Rectangle rb) {
        int cx = rb.x + rb.width / 2;
        int cy = rb.y + rb.height / 2;
        postMouse(owner, SWT.MouseDown, cx, cy, 1);
        postMouse(owner, SWT.MouseUp, cx, cy, 1);
        fireSelection(owner, item, SWT.DefaultSelection);
    }

    private static Combo asCombo(Control control) {
        if (!(control instanceof Combo)) {
            throw new IllegalArgumentException("not a Combo but " + control.getClass().getSimpleName());
        }
        return (Combo) control;
    }

    private void selectComboItem(Combo combo, String value) {
        int item = combo.indexOf(value);
        if (item < 0) {
            throw new IllegalArgumentException("combo has no item '" + value + "' among " + Arrays.toString(combo.getItems()));
        }
        combo.setFocus();
        combo.select(item);
        fireSelection(combo, null, SWT.Selection);
    }

    /**
     * Scroll widget {@code #index} (from {@code /widgets}) into view via the nearest
     * {@link ScrolledComposite} ancestor. If {@code #index} IS a ScrolledComposite and {@code y}
     * is passed, sets the origin directly instead.
     */
    private String scroll(Map<String, String> q) {
        int index = parseInt(require(q, "index"));
        AtomicReference<String> result = new AtomicReference<>();
        runUi(() -> {
            Control control = byTreeIndex(index, q.get("guard"));
            if (control instanceof ScrolledComposite && q.containsKey("y")) {
                ScrolledComposite sc = (ScrolledComposite) control;
                sc.setOrigin(parseInt(q.getOrDefault("x", "0")), parseInt(q.get("y")));
                result.set("origin of #" + index + " set to " + sc.getOrigin());
                return;
            }
            Composite ancestor = control.getParent();
            while (ancestor != null && !(ancestor instanceof ScrolledComposite)) {
                ancestor = ancestor.getParent();
            }
            if (ancestor == null) {
                result.set("no ScrolledComposite ancestor for #" + index + " - already in view");
                return;
            }
            ((ScrolledComposite) ancestor).showControl(control);
            result.set("scrolled #" + index + " " + describe(control) + " into view");
        });
        return result.get();
    }

    // ---- raw SWT tree walk ----------------------------------------------------------------------

    /**
     * The control at a {@code /widgets} index, same depth-first order. {@code guard} (a class simple
     * name, may be null) rejects an index that now points at another kind of control because the tree
     * changed after it was read. UI thread only.
     */
    private Control byTreeIndex(int index, String guard) {
        List<Control> all = new ArrayList<>();
        for (Shell shell : display.getShells()) {
            collect(shell, all);
        }
        if (index < 0 || index >= all.size()) {
            throw new IllegalArgumentException("index out of range: " + index + " (0.." + (all.size() - 1) + ")");
        }
        Control control = all.get(index);
        if (guard != null && !guard.equals(typesOf(control).get(0))) {
            throw new IllegalStateException("stale index #" + index + ": expected " + guard + " but found "
                    + describe(control));
        }
        return control;
    }

    /** A control's bounds in its shell's client coordinates (where the screenshot draws). */
    private Rectangle inShell(Shell shell, Control control) {
        if (control.getShell() != shell) {
            throw new IllegalArgumentException(describe(control) + " is not in the captured shell \"" + shell.getText() + "\"");
        }
        return control == shell ? shell.getClientArea() : display.map(control.getParent(), shell, control.getBounds());
    }

    /** Class simple names up to {@code Control}, most specific first; anonymous classes (no name) skipped. */
    private static List<String> typesOf(Control control) {
        List<String> types = new ArrayList<>();
        for (Class<?> c = control.getClass(); c != null && Control.class.isAssignableFrom(c); c = c.getSuperclass()) {
            if (!c.getSimpleName().isEmpty()) {
                types.add(c.getSimpleName());
            }
        }
        return types;
    }

    private void collect(Control control, List<Control> list) {
        list.add(control);
        if (control instanceof Composite) {
            for (Control child : ((Composite) control).getChildren()) {
                collect(child, list);
            }
        }
    }

    private void dumpTree(Control control, int depth, StringBuilder sb, AtomicInteger counter) {
        int index = counter.getAndIncrement();
        indent(depth, sb);
        sb.append('#').append(index).append(' ').append(describe(control));
        String data = describeData(control.getData());
        if (data != null) {
            sb.append("  ").append(data);
        }
        sb.append('\n');
        if (control instanceof Composite) {
            for (Control child : ((Composite) control).getChildren()) {
                dumpTree(child, depth + 1, sb, counter);
            }
        }
    }

    /**
     * One control per line, tab-separated: index, shell (position in {@code getShells()}), depth,
     * types (class simple names up to {@code Control}, so a locator can match a base class),
     * text, flags, items (rows/entries joined by U+001F), data.
     */
    private void dumpTsv(Control control, int shell, int depth, StringBuilder sb, AtomicInteger counter) {
        StringBuilder flags = new StringBuilder();
        flag(flags, control.isVisible(), "visible");
        flag(flags, control.isEnabled(), "enabled");
        flag(flags, control == display.getActiveShell(), "active");
        flag(flags, control == display.getFocusControl(), "focused");
        String toggle = toggleState(control);
        flag(flags, !toggle.isEmpty(), toggle.contains("on") ? "on" : "off");

        sb.append(counter.getAndIncrement()).append('\t').append(shell).append('\t').append(depth)
                .append('\t').append(String.join(",", typesOf(control)))
                .append('\t').append(tsv(textOf(control)))
                .append('\t').append(flags)
                .append('\t').append(tsv(itemsOf(control)))
                .append('\t').append(tsv(describeData(control.getData())))
                .append('\n');
        if (control instanceof Composite) {
            for (Control child : ((Composite) control).getChildren()) {
                dumpTsv(child, shell, depth + 1, sb, counter);
            }
        }
    }

    private static void flag(StringBuilder flags, boolean set, String name) {
        if (set) {
            flags.append(flags.length() == 0 ? "" : ",").append(name);
        }
    }

    /** The label a user reads on the control; custom canvas widgets (SquareButton...) via {@code getText()}. */
    private String textOf(Control c) {
        if (c instanceof Table || c instanceof Tree || c instanceof org.eclipse.swt.widgets.List) {
            return "";
        }
        if (c instanceof Shell) {
            return ((Shell) c).getText();
        }
        return reflectGet(c, "getText");
    }

    private String itemsOf(Control c) {
        List<String> items = new ArrayList<>();
        if (c instanceof Table) {
            Table t = (Table) c;
            int columns = Math.max(1, t.getColumnCount());
            for (int i = 0; i < Math.min(t.getItemCount(), TSV_ITEMS); i++) {
                String[] cells = new String[columns];
                for (int col = 0; col < columns; col++) {
                    cells[col] = nz(t.getItem(i).getText(col));
                }
                items.add(String.join(" | ", cells));
            }
        } else if (c instanceof Tree) {
            for (TreeItem item : ((Tree) c).getItems()) {
                items.add(nz(item.getText()));
            }
        } else if (c instanceof Combo) {
            items.addAll(Arrays.asList(((Combo) c).getItems()));
        } else if (c instanceof org.eclipse.swt.widgets.List) {
            items.addAll(Arrays.asList(((org.eclipse.swt.widgets.List) c).getItems()));
        }
        return String.join(String.valueOf(ITEM_SEPARATOR), items.subList(0, Math.min(items.size(), TSV_ITEMS)));
    }

    private static String tsv(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\r', ' ').replace('\n', ' ');
    }

    /**
     * Render a control's {@code getData()} payload compactly - for SquareButton tiles whose data is
     * a {@code MenuItem}/{@code MenuGroup}/{@code SuperGroup}. Uses reflection (no domain coupling):
     * shows {@code Type#id "name"} when {@code getId()}/{@code getName()} exist, else a trimmed toString.
     */
    private String describeData(Object data) {
        if (data == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder("data=").append(data.getClass().getSimpleName());
        String id = reflectGet(data, "getId");
        String name = reflectGet(data, "getName");
        if (id != null) {
            sb.append('#').append(id);
        }
        if (name != null) {
            sb.append(" \"").append(name).append('"');
        }
        if (id == null && name == null) {
            String s = String.valueOf(data);
            sb.append('(').append(s.length() > 50 ? s.substring(0, 50) + "..." : s).append(')');
        }
        return sb.toString();
    }

    private String reflectGet(Object o, String getter) {
        try {
            Method m = o.getClass().getMethod(getter);
            Object r = m.invoke(o);
            return r == null ? null : String.valueOf(r);
        } catch (Exception ignore) {
            return null;
        }
    }

    /** Fire a selection-family event ({@code SWT.Selection} / {@code SWT.DefaultSelection}) on a
     *  control, optionally carrying the {@code item} (e.g. the selected {@link TableItem}). */
    private void fireSelection(Control control, Widget item, int type) {
        Event e = new Event();
        e.widget = control;
        e.item = item;
        e.type = type;
        control.notifyListeners(type, e);
    }

    private String describe(Control c) {
        String type = c.getClass().getSimpleName();
        String state = toggleState(c) + (c.isEnabled() ? "" : " [disabled]") + (c.isVisible() ? "" : " [hidden]");
        if (c instanceof Button) {
            return type + " \"" + nz(((Button) c).getText()) + "\"" + state;
        }
        if (c instanceof Label) {
            return type + " \"" + nz(((Label) c).getText()) + "\"" + state;
        }
        if (c instanceof Combo) {
            Combo combo = (Combo) c;
            return type + " selection=\"" + nz(combo.getText()) + "\" items=" + combo.getItemCount() + state;
        }
        if (c instanceof Text) {
            return type + " \"" + nz(((Text) c).getText()) + "\"" + state;
        }
        if (c instanceof Table) {
            return type + " rows=" + tableSummary((Table) c) + state;
        }
        if (c instanceof Tree) {
            return type + " rows=" + treeSummary((Tree) c) + state;
        }
        // custom widgets (SquareButton, SvgSquareButton...) that carry a label
        String text = reflectGet(c, "getText");
        return type + (text != null && !text.isEmpty() ? " \"" + text + "\"" : "") + state;
    }

    /**
     * On/off marker ({@code [on]}/{@code [off]}) for the controls that carry a boolean state, so a
     * toggle's position is visible in {@code /widgets} - a screenshot is the only other way to read
     * it. Covers check/radio/toggle {@link Button}s and any switch-like control exposing a boolean
     * {@code getSelection()} (Nebula {@code RoundedSwitch}). Push buttons return "".
     */
    private String toggleState(Control c) {
        if (c instanceof Button) {
            return (c.getStyle() & (SWT.CHECK | SWT.RADIO | SWT.TOGGLE)) == 0
                    ? "" : (((Button) c).getSelection() ? " [on]" : " [off]");
        }
        // Only switch-like widgets and those that say isToggle(), not every push button/tile that happens to expose getSelection().
        try {
            if (!c.getClass().getSimpleName().toLowerCase().contains("switch")
                    && !Boolean.TRUE.equals(c.getClass().getMethod("isToggle").invoke(c))) {
                return "";
            }
            Method m = c.getClass().getMethod("getSelection");
            if (m.getReturnType() == boolean.class) {
                return Boolean.TRUE.equals(m.invoke(c)) ? " [on]" : " [off]";
            }
        } catch (Exception ignore) {
            // no boolean getSelection() - not a toggle
        }
        return "";
    }

    private String tableSummary(Table t) {
        StringBuilder sb = new StringBuilder().append(t.getItemCount());
        if (t.getItemCount() > 0) {
            sb.append(" [");
            for (int i = 0; i < Math.min(t.getItemCount(), 10); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append('"').append(nz(t.getItem(i).getText())).append('"');
            }
            sb.append(']');
        }
        return sb.toString();
    }

    private String treeSummary(Tree t) {
        StringBuilder sb = new StringBuilder().append(t.getItemCount());
        if (t.getItemCount() > 0) {
            sb.append(" [");
            for (int i = 0; i < Math.min(t.getItemCount(), 10); i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append('"').append(nz(t.getItem(i).getText())).append('"');
            }
            sb.append(']');
        }
        return sb.toString();
    }

    // ---- plumbing -------------------------------------------------------------------------------

    private interface Handler {
        String handle(Map<String, String> query) throws Exception;
    }

    /** A failing request is timed too: the "UI thread busy" timeout is itself a measurement. */
    private HttpHandler wrap(Handler handler) {
        return exchange -> {
            long started = System.nanoTime();
            String body;
            int code = 200;
            try {
                Map<String, String> query = parseQuery(exchange);
                if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                    query.put(BODY, readBody(exchange));
                }
                body = handler.handle(query);
                if (body == null) {
                    body = "ok";
                }
            } catch (Exception e) {
                code = 500;
                body = "ERROR: " + e.getClass().getSimpleName() + ": " + nz(e.getMessage());
                log.warn("SWTBot bridge " + exchange.getRequestURI() + " -> " + body, e);
            }
            long totalMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
            String timing = "-- ms total=" + totalMs;
            if (totalMs >= lagThresholdMs) {
                log.warn("SWTBot bridge SLOW " + exchange.getRequestURI() + " " + timing);
            } else {
                log.debug("SWTBot bridge " + exchange.getRequestURI() + " " + timing);
            }
            send(exchange, code, body + (body.endsWith("\n") ? "" : "\n") + timing + "\n");
        };
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) {
                out.write(buffer, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private void send(HttpExchange exchange, int code, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private Map<String, String> parseQuery(HttpExchange exchange) {
        Map<String, String> map = new HashMap<>();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) {
                map.put(decode(pair), "");
            } else {
                map.put(decode(pair.substring(0, eq)), decode(pair.substring(eq + 1)));
            }
        }
        return map;
    }

    private static String decode(String s) {
        try {
            return URLDecoder.decode(s, "UTF-8");
        } catch (Exception e) {
            return s;
        }
    }

    /**
     * Run on the UI thread and block until done (SWTBot-free raw SWT access), but give up after
     * {@link #UI_TIMEOUT_MS}. A plain {@code display.syncExec} blocks forever when the UI thread is
     * busy (modal dialog / nested event loop), and with a shared HTTP executor that freezes the whole
     * bridge. Here we post via {@code asyncExec} and await a latch with a timeout: a stuck UI thread
     * yields a clear error and frees the request thread instead of hanging indefinitely.
     */
    private void runUi(Runnable runnable) {
        if (display.isDisposed()) {
            throw new IllegalStateException("display is disposed");
        }
        if (Thread.currentThread() == display.getThread()) {
            runnable.run();
            return;
        }
        long box = findMessageBox();
        if (box != 0) {
            throw new IllegalStateException("native message box is open, answer it with /message-box?button=...\n"
                    + describeMessageBox(box));
        }
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<RuntimeException> failure = new AtomicReference<>();
        // A modal opened by the request keeps the task running past the timeout; nobody reads its failure then.
        AtomicBoolean abandoned = new AtomicBoolean();
        AtomicReference<Shell[]> shellsBefore = new AtomicReference<>();
        display.asyncExec(() -> {
            try {
                shellsBefore.set(display.getShells());
                runnable.run();
            } catch (RuntimeException e) {
                failure.set(e);
            } catch (Throwable t) {
                failure.set(new RuntimeException(t));
            } finally {
                latch.countDown();
                if (abandoned.get() && failure.get() != null) {
                    log.error("SWTBot bridge: UI task failed after its request timed out", failure.get());
                }
            }
        });
        try {
            long deadline = System.currentTimeMillis() + UI_TIMEOUT_MS;
            while (!latch.await(200, TimeUnit.MILLISECONDS)) {
                // the task opened a dialog and runs its event loop: the action is done, the dialog is the next step's
                if (shellsBefore.get() != null && opensShell(shellsBefore.get()) || findMessageBox() != 0) {
                    abandoned.set(true);
                    return;
                }
                if (System.currentTimeMillis() > deadline) {
                    abandoned.set(true);
                    log.warn("SWTBot bridge: UI thread busy, timed out after " + UI_TIMEOUT_MS + "ms");
                    throw new IllegalStateException("UI thread busy: timed out after " + UI_TIMEOUT_MS + "ms");
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while waiting for UI thread");
        }
        RuntimeException e = failure.get();
        if (e != null) {
            throw e;
        }
    }

    private String messageBox(Map<String, String> q) throws InterruptedException {
        long deadline = System.currentTimeMillis() + Long.parseLong(q.getOrDefault("timeout", "5000"));
        long box;
        while ((box = findMessageBox()) == 0) {
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("no native message box");
            }
            Thread.sleep(100);
        }
        String description = describeMessageBox(box);
        String button = q.get("button");
        if (button == null) {
            return description;
        }
        for (long child = OS.GetWindow(box, OS.GW_CHILD); child != 0; child = OS.GetWindow(child, OS.GW_HWNDNEXT)) {
            if ("Button".equals(windowClass(child)) && windowText(child).replace("&", "").equalsIgnoreCase(button)) {
                // posted, not sent: the box closes on its own thread and its caller goes on, this request does not wait
                OS.PostMessage(box, OS.WM_COMMAND, OS.GetWindowLong(child, GWL_ID), child);
                // the press is posted: wait for the box to go, or the next step finds it still open
                long closeBy = System.currentTimeMillis() + 5000;
                while (OS.IsWindowVisible(box) &&System.currentTimeMillis() < closeBy) {
                    Thread.sleep(20);
                }
                return description + "pressed \"" + button + "\"\n";
            }
        }
        throw new IllegalArgumentException("no button \"" + button + "\"\n" + description);
    }

    /** A visible native MessageBox of the UI thread, or 0. Win32 only, callable from any thread. SWT dialog
     *  shells share its #32770 class, but a MessageBox has only Static/Button inside. */
    private long findMessageBox() {
        if (uiThreadId == 0) {
            return 0;
        }
        for (long h = OS.GetWindow(OS.GetDesktopWindow(), OS.GW_CHILD); h != 0; h = OS.GetWindow(h, OS.GW_HWNDNEXT)) {
            if (OS.IsWindowVisible(h) && OS.GetWindowThreadProcessId(h, new int[1]) == uiThreadId
                    && "#32770".equals(windowClass(h)) && hasOnlyNativeChildren(h)) {
                return h;
            }
        }
        return 0;
    }

    /** A shell without anything inside, like the shade behind a dialog, is not a message box either. */
    private boolean hasOnlyNativeChildren(long hwnd) {
        long first = OS.GetWindow(hwnd, OS.GW_CHILD);
        for (long child = first; child != 0; child = OS.GetWindow(child, OS.GW_HWNDNEXT)) {
            String type = windowClass(child);
            if (!type.equals("Static") && !type.equals("Button")) {
                return false;
            }
        }
        return first != 0;
    }

    private String describeMessageBox(long box) {
        StringBuilder sb = new StringBuilder("title=\"").append(windowText(box)).append("\"\n");
        for (long child = OS.GetWindow(box, OS.GW_CHILD); child != 0; child = OS.GetWindow(child, OS.GW_HWNDNEXT)) {
            String text = windowText(child);
            if (!text.isEmpty()) {
                sb.append("Button".equals(windowClass(child)) ? "button" : "text").append("=\"").append(text).append("\"\n");
            }
        }
        return sb.toString();
    }

    private String windowText(long hwnd) {
        int length = OS.GetWindowTextLength(hwnd);
        TCHAR buffer = new TCHAR(0, length + 1);
        OS.GetWindowText(hwnd, buffer, length + 1);
        return buffer.toString(0, length);
    }

    private String windowClass(long hwnd) {
        TCHAR buffer = new TCHAR(0, 256);
        int length = OS.GetClassName(hwnd, buffer, 256);
        return buffer.toString(0, length);
    }

    /** A visible shell that was not among {@code before} - asked through the UI thread, which a dialog's loop still serves. */
    private boolean opensShell(Shell[] before) throws InterruptedException {
        AtomicBoolean opened = new AtomicBoolean();
        CountDownLatch probed = new CountDownLatch(1);
        display.asyncExec(() -> {
            List<Shell> old = Arrays.asList(before);
            opened.set(Arrays.stream(display.getShells()).anyMatch(s -> !old.contains(s) && s.isVisible()));
            probed.countDown();
        });
        return probed.await(200, TimeUnit.MILLISECONDS) && opened.get();
    }

    private static String require(Map<String, String> q, String key) {
        String v = q.get(key);
        if (v == null || v.isEmpty()) {
            throw new IllegalArgumentException("missing required query param: " + key);
        }
        return v;
    }

    private static int parseInt(String s) {
        return Integer.parseInt(s.trim());
    }

    private static void indent(int depth, StringBuilder sb) {
        for (int i = 0; i < depth; i++) {
            sb.append("  ");
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
