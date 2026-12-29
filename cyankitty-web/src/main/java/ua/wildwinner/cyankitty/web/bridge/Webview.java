package ua.wildwinner.cyankitty.web.bridge;

import com.sun.jna.Function;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.ptr.PointerByReference;
import lombok.extern.slf4j.Slf4j;

import java.io.Closeable;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

import static ua.wildwinner.cyankitty.web.bridge.WebviewNative.N;

/**
 * Java 8 compatible wrapper around the native webview library.
 *
 * Threading model:
 *  - The webview event loop is blocking ({@link #run()}).
 *  - Call {@link #run()} on a dedicated daemon thread.
 *  - All JS eval / navigate / bind calls MUST be made before {@link #run()} is
 *    called (or dispatched via {@link #dispatch(Runnable)} after).
 *  - Bind callbacks arrive on the webview's native thread.
 *
 * Usage:
 * <pre>
 *   Webview wv = new Webview(false, swtHwnd);
 *   wv.bind("myFunc", req -> { ... return "null"; });
 *   wv.loadURL(url);
 *   Thread t = new Thread(wv);
 *   t.setDaemon(true);
 *   t.start();
 * </pre>
 */
@Slf4j
public class Webview implements Closeable, Runnable {

    /** Native webview pointer (opaque handle). */
    public final long $pointer;

    private final AtomicBoolean closed = new AtomicBoolean(false);

    /**
     * The native side of every callback we hand out, kept alive for as long as this webview is.
     *
     * <p>JNA allocates a native trampoline per {@link com.sun.jna.Callback} object and holds that
     * object only weakly: once nothing in Java references it, the collector takes it and JNA frees
     * the trampoline. The C++ side still holds the pointer and still calls it, and the call lands
     * in JNA's dispatcher, which finds no Java object behind it and returns. No error, no crash —
     * the page keeps running, clicks keep firing, and nothing ever reaches Java again. That is the
     * bridge death we were chasing: it arrives with a garbage collection, not with anything the
     * engine did.</p>
     */
    private final Map<String, WebviewNative.BindCallback> bindings =
            new ConcurrentHashMap<>();

    /** Work handed to the event loop, in the order the loop will be told about it. */
    private final Queue<Runnable> dispatched = new ConcurrentLinkedQueue<>();

    /** Used by the event loop only. */
    private boolean dispatching;

    /**
     * One callback for every dispatch, so there is exactly one reference to keep.
     *
     * <p>Strictly one handler at a time: while the library binds a function it takes all start scripts off
     * and pumps messages until they are back. A navigation run from inside that pump opened a page
     * without them, deaf to Java, and the engine was taken for dead.</p>
     */
    private final WebviewNative.DispatchCallback dispatchCallback = (pointer, arg) -> {
        if (dispatching) {
            return; // the handler that is pumping runs the rest when it is done
        }
        dispatching = true;
        for (Runnable handler = dispatched.poll(); handler != null; handler = dispatched.poll()) {
            try {
                handler.run();
            } catch (Throwable e) {
                log.error("webview dispatch error", e);
            }
        }
        dispatching = false;
    };

    /**
     * The one page file this webview navigates to, rewritten in place. A file per navigation
     * left thousands of them behind — deleteOnExit only fires on a clean JVM exit, and a POS
     * that is killed or crashes never gets there — and put every one through the virus scanner
     * on its way into the renderer.
     */
    private java.io.File pageFile;

    /** Bumped per navigation and put in the query string, so the engine does not reuse the last document. */
    private int pageVersion;

    /**
     * Creates a standalone (top-level) webview window.
     *
     * @param debug enable DevTools / inspect element
     */
    public Webview(boolean debug) {
        this(debug, (PointerByReference) null);
    }

    /**
     * Creates a webview embedded in an existing native window.
     *
     * @param debug  enable DevTools
     * @param hwnd   native Win32 HWND as a {@code long} (from SWT {@code Composite.handle})
     */
    public Webview(boolean debug, long hwnd) {
        this(debug, new PointerByReference(new Pointer(hwnd)));
    }

    /**
     * @param debug         enable DevTools
     * @param windowPointer native parent window pointer (may be null)
     */
    public Webview(boolean debug, PointerByReference windowPointer) {
        $pointer = N.webview_create(debug, windowPointer);
        if ($pointer == 0) {
            throw new RuntimeException("webview_create() returned NULL – Edge WebView2 runtime may not be installed");
        }
    }

    public void loadURL(String url) {
        N.webview_navigate($pointer, url == null ? "about:blank" : url);
    }

    public void setHTML(String html) {
        N.webview_set_html($pointer, html == null ? "" : html);
    }

    /**
     * Writes {@code html} to a temp file and navigates to it via a {@code file:///} URL.
     * This is the preferred alternative to {@link #setHTML(String)} because Edge WebView2
     * silently ignores {@code webview_set_html} when called before the event loop is fully
     * running, or may apply {@code data:} URL security restrictions.
     *
     * <p>Must be called after {@link #run()} has started (use {@link #dispatch(Runnable)}).</p>
     */
    public void setText(String html) {
        try {
            if (pageFile == null) {
                pageFile = java.io.File.createTempFile("cyankitty_page_", ".html");
                pageFile.deleteOnExit();
            }
            java.nio.file.Files.write(pageFile.toPath(),
                    (html == null ? "" : html).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            // ?v= so the engine re-reads the file instead of serving the previous document
            loadURL(pageFile.toURI().toString() + "?v=" + (++pageVersion));
        } catch (Exception e) {
            log.error("setText failed, falling back to setHTML", e);
            setHTML(html);
        }
    }

    /**
     * Injects a script that runs on every page load (before window.onload).
     */
    public void setInitScript(String script) {
        N.webview_init($pointer, script);
    }

    /**
     * Evaluates JavaScript on the webview thread (non-blocking; dispatched).
     * Alias: {@link #execute(String)} — matches SWT Browser public API.
     */
    public void eval(final String script) {
        dispatch(() -> N.webview_eval($pointer, script));
    }

    /**
     * Gives the page a {@code message} event of {@code chrome.webview}. For data, where {@link #eval} is for code: the
     * engine keeps the text of every script it has run and does not let go of it, a page that was sent
     * a megabyte 600 times took 1.7 GB.
     */
    public void postJson(String json) {
        dispatch(() -> {
            Pointer controller = new Pointer(N.webview_get_native_handle($pointer, 2));
            PointerByReference core = new PointerByReference();
            check(call(controller, 25, core)); // ICoreWebView2Controller::get_CoreWebView2
            try {
                check(call(core.getValue(), 32, new WString(json))); // ICoreWebView2::PostWebMessageAsJson
            } finally {
                call(core.getValue(), 2); // Release
            }
        });
    }

    /** @param method its place in the interface, as in WebView2.h */
    private static int call(Pointer object, int method, Object... args) {
        Object[] all = new Object[args.length + 1];
        all[0] = object;
        System.arraycopy(args, 0, all, 1, args.length);
        Pointer methods = object.getPointer(0);
        return Function.getFunction(methods.getPointer((long) method * Native.POINTER_SIZE), Function.ALT_CONVENTION).invokeInt(all);
    }

    private static void check(int result) {
        if (result < 0) {
            throw new IllegalStateException("WebView2 refused a message: 0x" + Integer.toHexString(result));
        }
    }

    /**
     * Alias for {@link #eval(String)} — matches SWT Browser public API.
     */
    public void execute(String js) {
        eval(js);
    }

    /**
     * Registers a Java function callable from JavaScript as {@code name(...args)}.
     *
     * The {@code handler} receives the raw JSON argument array string (e.g. {@code [1,"foo"]})
     * and must return a JSON value string (or {@code "null"}).
     *
     * Callbacks arrive on the webview native thread. Dispatch to SWT via
     * {@code display.syncExec()} inside the handler.
     */
    public void bind(final String name, final BindHandler handler) {
        WebviewNative.BindCallback callback = (id, req, arg) -> {
            String result = "";
            int status = 0;
            try {
                result = handler.handle(req);
                if (result == null) result = "";
            } catch (Throwable e) {
                status = 1;
                result = "\"" + escapeJson(e.getMessage() != null ? e.getMessage() : e.toString()) + "\"";
                log.error("webview bind '{}' error", name, e);
            }
            N.webview_return($pointer, id, status, result);
        };
        bindings.put(name, callback);   // see the field: an unreferenced callback stops delivering
        N.webview_bind($pointer, name, callback, 0);
    }

    /**
     * Alias for {@link #bind(String, BindHandler)} — matches SWT Browser BrowserFunction API.
     */
    public void addBrowserFunction(String name, BindHandler handler) {
        bind(name, handler);
    }

    public void unbind(String name) {
        N.webview_unbind($pointer, name);
        bindings.remove(name);
    }

    /**
     * Schedules {@code handler} to run on the webview event loop thread.
     */
    public void dispatch(final Runnable handler) {
        // Queue first, then post: the message only says that there is something in the queue.
        dispatched.add(handler);
        N.webview_dispatch($pointer, dispatchCallback, 0);
    }

    public void setTitle(String title) {
        N.webview_set_title($pointer, title);
    }

    public void setSize(int width, int height) {
        N.webview_set_size($pointer, width, height, 0);
    }

    public long getNativeWindowPointer() {
        return N.webview_get_window($pointer);
    }

/**
     * Gets the m_widget HWND (internal webview child window).
     * Kind=1 in webview_get_native_handle corresponds to UI_WIDGET.
     */
    public long getWidgetWindowPointer() {
        return N.webview_get_native_handle($pointer, 1);
    }

    /**
     * Runs the webview event loop. <b>Blocking</b> — call from a dedicated thread.
     * Returns when the webview is closed.
     */
    @Override
    public void run() {
        N.webview_run($pointer);
        N.webview_destroy($pointer);
    }

    /**
     * Closes the webview, causing {@link #run()} to return. From any thread: the library stops the loop of the
     * thread that asks, so it is the loop itself that has to.
     */
    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            dispatch(() -> N.webview_terminate($pointer));
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r");
    }

    /**
     * Handler for JS→Java bindings registered via {@link #bind(String, BindHandler)}.
     */
    public interface BindHandler {
        /**
         * @param req JSON array string of arguments, e.g. {@code ["arg1", 42]}
         * @return  JSON result string (return to JS Promise)
         */
        String handle(String req) throws Throwable;
    }
}
