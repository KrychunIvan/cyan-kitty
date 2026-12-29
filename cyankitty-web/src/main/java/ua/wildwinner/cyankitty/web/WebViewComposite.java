package ua.wildwinner.cyankitty.web;

import com.google.gson.Gson;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Ole32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinUser;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.ControlAdapter;
import org.eclipse.swt.events.ControlEvent;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.web.component.WebViewAdapter;
import ua.wildwinner.cyankitty.web.bridge.Webview;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * A reusable SWT {@link Composite} backed by the native Edge WebView2 engine.
 *
 * <h3>React-style component model</h3>
 * <pre>
 *   // Java → JS
 *   webView.pushData("update", "{\"items\":[...]}");
 *
 *   // JS → Java
 *   webView.onEvent("itemAdded", args -&gt; handleItem(args[0]));
 *
 *   // JS side (page must define):
 *   window.__kit_data = function(channel, data) { ... };
 *   window.itemAdded({id: 42});   // triggers onEvent handler
 * </pre>
 *
 * <h3>Look</h3>
 * Every page has the variables of the theme under the names of theme.css: {@code var(--color-accent)},
 * {@code var(--button)}. {@link Styles#use} goes before the first page.
 *
 * <h3>Threading rules</h3>
 * <ul>
 *   <li>SWT API ({@code getBounds}, {@code isDisposed}, {@code handle}) — SWT thread only.</li>
 *   <li>Webview navigation / eval — must run on the webview event-loop thread via
 *       {@link Webview#dispatch}. {@link Webview#eval} already dispatches internally.</li>
 *   <li>{@link Webview#bind} is safe to call from any thread <em>before</em>
 *       {@code run()} starts. After that use {@link #addBrowserFunction} which handles queuing.</li>
 * </ul>
 *
 * <h3>Lifecycle</h3>
 * <pre>
 *   WebViewComposite wvc = new WebViewComposite(parent, SWT.NONE);
 *   wvc.onEvent("myEvent", args -&gt; handleEvent(args));
 *   wvc.onReady(() -&gt; wvc.setText(html));
 * </pre>
 */
@Slf4j
public class WebViewComposite extends Composite {

    /**
     * How long a navigation gets to prove the engine is alive before it counts as dead.
     * A live engine answers in ~30 ms, so this is generous by two orders of magnitude on
     * purpose: startup and other load spikes must never be mistaken for a dead renderer,
     * and the price of the margin is only how long a dead engine's last frame stays up.
     */
    private static final int NAVIGATION_DEADLINE_MS = 2500;

    /** Consecutive failed restarts — reset as soon as the engine answers again. */
    private static final int MAX_ENGINE_RESTARTS = 3;

    /** The parent of windows nobody sees. */
    private static final WinDef.HWND HWND_MESSAGE = new WinDef.HWND(Pointer.createConstant(-3));

    private static final Gson GSON = new Gson();

    /** Everything the page prints. Its own logger so logback can route or silence it apart from ours. */
    private static final Logger jsLog = LoggerFactory.getLogger("webview.js");

    // volatile: written on webview thread, read on SWT thread
    private volatile Webview webview;
    private volatile boolean webviewReady = false;
    private Thread webviewThread;
    /** The event loop of the current engine takes orders. */
    private volatile boolean looping;
    /** For the webview thread, which may not ask the widget itself. */
    private volatile boolean released;

    /** Callbacks registered before the webview is ready; fired once on the SWT thread after warmup. */
    private final List<Runnable> onReadyCallbacks = new ArrayList<>();

    /** Listeners fired on every page load (on the SWT thread). */
    private final List<Runnable> onPageLoadedListeners = new ArrayList<>();

    /** Who waits for the result of a script, by the number of the script. */
    private final Map<String, Consumer<String>> evaluations = new ConcurrentHashMap<>();
    private final AtomicInteger evalCounter = new AtomicInteger(0);

    /** True after the initial about:blank has loaded — ensures WebView2 is warmed up. */
    private volatile boolean initialPageLoaded = false;

    /** True once an engine has come up here at all; stays true while a later one is rebuilt. */
    private volatile boolean engineStartedOnce = false;

    /** Anything proving the engine still runs script: a document start or a finished page load. */
    private final AtomicInteger aliveTicks = new AtomicInteger();

    /** Notified on the SWT thread when the engine is gone for good. */
    private final List<Runnable> engineFailedListeners = new ArrayList<>();

    /** Last content handed to the engine, re-loaded into a restarted one. */
    private volatile String lastHtml;
    private volatile String lastUrl;

    /** Engine restarts so far — capped, so a machine with no working WebView2 stops trying. */
    private int engineRestarts;

    /**
     * Every binding registered through {@link #addBrowserFunction}, kept for the life of the
     * composite: they are applied before the event loop starts, and applied again to a
     * restarted engine, so a caller registers its bindings once and never thinks about it.
     */
    private final Map<String, Webview.BindHandler> binds = new LinkedHashMap<>();
    /** Guarded by {@link #binds}: a function added while the engine starts goes to it as well. */
    private boolean bindsApplied;

    public WebViewComposite(Composite parent, int style) {
        super(parent, style);

        // Initialise the native webview once the HWND exists (SWT assigns handle synchronously).
        getDisplay().asyncExec(() -> initNativeWebview());

        // In embedded mode, webview does NOT register its WndProc on our SWT composite,
        // so resize_widget() is never called automatically. We must call it manually.
        addControlListener(new ControlAdapter() {
            @Override
            public void controlResized(ControlEvent e) {
                if (!isDisposed() && webview != null) {
                    Rectangle r = getBounds();
                    log.debug("SWT composite resized to {}x{}", r.width, r.height);
                    final int rw = r.width, rh = r.height;
                    webview.dispatch(() -> resizeWidgetWindow(rw, rh));
                }
            }
        });

        // After each page load, re-send current bounds to WebView2. When navigating to a
        // new URL (e.g. file:// temp page), WebView2 resets its internal put_Bounds() state and
        // won't render until it receives WM_SIZE. Registered here rather than per engine: a
        // restart would otherwise add a second copy of this listener.
        addPageLoadedListener(() -> {
            if (isDisposed() || webview == null) {
                return;
            }
            Rectangle r = getBounds();
            log.debug("page loaded — refreshing WebView2 bounds {}x{}", r.width, r.height);
            final int rw = r.width, rh = r.height;
            webview.dispatch(() -> resizeWidgetWindow(rw, rh));
        });

        addDisposeListener(e -> release());
    }

    /** Lets the engine end by itself, in a window of its own: ours is about to be destroyed. */
    private void release() {
        released = true;
        forEachEngineWindow(new WinDef.HWND(new Pointer(handle)), w -> User32.INSTANCE.SetParent(w, HWND_MESSAGE));
        if (looping) {
            webview.close();
        } // else its thread sees that nobody needs it any more
    }

    /**
     * An engine starts in a hidden window of its own thread and moves here when it is up. Our window may be closed at any
     * moment, and webview_create never returns once its parent is gone.
     */
    private Webview startEngine(WinDef.HWND target) {
        WinDef.RECT size = new WinDef.RECT();
        User32.INSTANCE.GetClientRect(target, size);
        WinDef.HWND cradle = User32.INSTANCE.CreateWindowEx(0, "Static", "", WinUser.WS_POPUP,
                0, 0, size.right, size.bottom, null, null, null, null);
        Webview engine = createWebview(Pointer.nativeValue(cradle.getPointer()));
        if (!released) {
            forEachEngineWindow(cradle, w -> User32.INSTANCE.SetParent(w, target));
        }

        return engine;
    }

    /** Blocks until WebView2 is up; must run on the thread that will run the event loop. */
    Webview createWebview(long hwnd) {
        return new Webview(false, hwnd);
    }

    private void initNativeWebview() {
        if (isDisposed()) return;

        // Also the restart path: forget the old engine (never terminated, see restartEngine)
        // so navigation defers until the new one is warm.
        webview = null;
        webviewReady = false;
        initialPageLoaded = false;
        looping = false;

        // Snapshot the HWND and the theme on the SWT thread before starting the webview
        // thread. All subsequent webview creation/init happens there.
        final long hwndCopy = handle;
        synchronized (binds) {
            bindsApplied = false;
        }
        final String themeStyles = GSON.toJson(Styles.getTheme().toCss());
        final Display display = getDisplay();

        // IMPORTANT: webview_create (and therefore m_widget / m_message_window creation)
        // MUST happen on the same thread that runs webview_run. In the new webview library,
        // dispatch() posts WM_APP to m_message_window, and GetMessageW() in run_impl reads
        // the current thread's queue. If creation and run happen on different threads, dispatch
        // messages are never delivered and the warmup about:blank never fires.
        webviewThread = new Thread(() -> {
            try {
                // webview API docs require CoInitializeEx(COINIT_APARTMENTTHREADED) before
                // webview_create when using embedded (existing window) mode.
                // SWT only initializes COM on the display thread, not on background threads.
                Ole32.INSTANCE.CoInitializeEx(null, 0x2 /* COINIT_APARTMENTTHREADED */);
                log.info("COM initialized on webview thread");

                // webview_create blocks (WebView2 env init via message pump) on THIS thread,
                // so m_message_window belongs to this thread — dispatch works correctly.
                webview = startEngine(new WinDef.HWND(new Pointer(hwndCopy)));
                log.info("webview_create returned for HWND={}", hwndCopy);
                if (released) {
                    webview.close();
                    webview.run(); // frees it
                    return;
                }

                // Before setInitScript: webview_bind and webview_init share one ordered list
                // of document-start scripts, so binding first means the __kit_console stub
                // exists by the time console-bridge.js patches console.
                webview.bind("__kit_console", req -> {
                    aliveTicks.incrementAndGet();
                    JsArguments args = new JsArguments(req);
                    logFromPage(args.get(0), args.get(1));
                    return "null";
                });

                // A navigation counts as landed only once a document starts. Page load is
                // no substitute: a heavy page can take seconds, while document start follows
                // the navigation itself, and a dead renderer reports neither.
                webview.bind("__kit_doc_start", req -> {
                    aliveTicks.incrementAndGet();
                    return "null";
                });

                String consoleBridge = loadResourceFile("ua/wildwinner/cyankitty/web/console-bridge.js");
                if (consoleBridge == null) {
                    log.warn("console-bridge.js not found in resources — page logs stay in the page");
                    consoleBridge = "";
                }

                // Inject view-runtime.js to define app object before page loads
                String viewRuntimeScript = loadResourceFile("ua/wildwinner/cyankitty/web/view-runtime.js");
                if (viewRuntimeScript != null) {
                    log.info("view-runtime.js loaded ({} bytes)", viewRuntimeScript.length());
                } else {
                    log.warn("view-runtime.js not found in resources, app object may be undefined");
                    viewRuntimeScript = "";
                }

                // Inject init script: the document-start ping first (nothing may run
                // before the engine's own liveness signal), then the console bridge (so even
                // view-runtime's logging is forwarded), then view-runtime.js, then our setup
                webview.setInitScript(
                    "if(window.__kit_doc_start)window.__kit_doc_start();" +
                    consoleBridge +
                    viewRuntimeScript +
                    // every page has the variables of the theme; they go after its own sheets
                    "(function(){var sheet=new CSSStyleSheet();sheet.replaceSync(" + themeStyles + ");" +
                    "document.adoptedStyleSheets=[sheet];})();" +
                    "window.__kit_data = window.__kit_data || function(channel, data) {};" +
                    "chrome.webview.addEventListener('message', function(e){" +
                    // ping back, even when the page throws: a component that only pushes state never navigates,
                    // and without an answer a dead bridge or renderer would go unnoticed until someone looks
                    "  if(window.__kit_doc_start)window.__kit_doc_start();" +
                    "  if(e.data.channel==='" + WebViewAdapter.RECEIVE_FN + "')window[e.data.channel](e.data.data);" +
                    "  else window.__kit_data(e.data.channel,e.data.data);" +
                    "});" +
                    "window.addEventListener('load', function(){" +
                    "  if(window.__kit_page_loaded) window.__kit_page_loaded();" +
                    "});"
                );

                webview.bind("__kit_result", req -> {
                    JsArguments args = new JsArguments(req);
                    Consumer<String> callback = evaluations.remove(args.get(0));
                    if (callback != null) {
                        later(display, () -> callback.accept(args.get(1)));
                    }
                    return "null";
                });

                // Bind page-loaded callback.
                webview.bind("__kit_page_loaded", req -> {
                    aliveTicks.incrementAndGet();
                    if (!initialPageLoaded) {
                        initialPageLoaded = true;
                        webviewReady = true;
                        engineStartedOnce = true;
                        log.info("WebViewComposite: webview ready (warmup complete)");
                        later(display, () -> {
                            for (Runnable cb : onReadyCallbacks) {
                                try { cb.run(); } catch (Exception ex) {
                                    log.error("onReady callback error", ex);
                                }
                            }
                            onReadyCallbacks.clear();
                        });
                    } else {
                        later(display, () -> {
                            for (Runnable listener : onPageLoadedListeners) {
                                try { listener.run(); } catch (Exception ex) {
                                    log.error("onPageLoaded listener error", ex);
                                }
                            }
                        });
                    }
                    return "null";
                });

                // Apply the caller's bindings — all of them, so a restarted engine
                // comes back with the same JS API the page was written against.
                synchronized (binds) {
                    binds.forEach(webview::bind);
                    bindsApplied = true;
                }

                log.info("WebViewComposite: webview initialised, HWND={}", hwndCopy);

                // Warmup navigation — dispatch posts to THIS thread's m_message_window queue.
                webview.dispatch(() -> webview.loadURL("about:blank"));

                // Run the event loop (blocks until webview.close() is called).
                looping = true;
                if (released) {
                    webview.close();
                }
                webview.run();
                if (released) {
                    log.debug("WebViewComposite: event loop ended with its window");
                } else {
                    log.warn("WebViewComposite: event loop exited — every later dispatch"
                            + " (navigation, eval, resize) is now dropped silently");
                }

            } catch (Throwable t) {
                if (released) {
                    log.debug("the window was closed before its engine started", t);
                    return;
                }
                // Throwable, not Exception: a missing/mismatched webview.dll surfaces as
                // UnsatisfiedLinkError from WebviewNative's static init, and swallowing
                // that made a hard failure look like a hang — onReady simply never fired.
                log.error("WebViewComposite: failed to initialise native webview", t);
                // Nothing else would ever retry: navigation stays deferred until onReady,
                // which a failed engine never fires. WebView2 creation has been seen to fail
                // once and succeed on the next try (two instances starting together).
                if (!display.isDisposed()) {
                    display.asyncExec(() -> restartEngine());
                }
            }
        });
        webviewThread.setDaemon(true);
        webviewThread.setName("WebViewComposite-event-loop");
        webviewThread.start();
    }

    /** On the SWT thread, unless the composite is gone by then. */
    private void later(Display display, Runnable action) {
        if (!released) {
            display.asyncExec(() -> {
                if (!isDisposed()) {
                    action.run();
                }
            });
        }
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed) {
        return new Point(
            wHint == SWT.DEFAULT ? 200 : wHint,
            hHint == SWT.DEFAULT ? 200 : hHint
        );
    }

    /**
     * Loads the given HTML string into the webview via a temporary file and {@code file:///} URL.
     *
     * <p>Uses {@link Webview#setText(String)} which is the reliable way to load HTML strings
     * in WebView2. The alternative {@code webview_set_html} silently fails or applies
     * security restrictions on content injection.
     *
     * <p>Deferred until {@code onReady} fires if the webview is not yet initialised.
     */
    public void setText(final String html) {
        lastHtml = html;
        lastUrl = null;
        if (webviewReady && webview != null) {
            log.debug("setText: html_len={}, using file:// URL method", html == null ? 0 : html.length());
            log.debug("setText: event loop {}", webviewThreadState());
            confirmAlive();
            webview.dispatch(() -> {
                log.debug("setText: navigating on the webview thread, {}", widgetState());
                webview.setText(html);  // Use temp file + file:// URL instead of setHTML
            });
        } else {
            log.debug("setText: deferred — webview not ready yet");
            onReady(() -> setText(html));
        }
    }

    /**
     * Navigates to the given URL.
     * Deferred until {@code onReady} fires if the webview is not yet initialised.
     */
    public void setUrl(final String url) {
        lastUrl = url;
        lastHtml = null;
        if (webviewReady && webview != null) {
            confirmAlive();
            webview.dispatch(() -> webview.loadURL(url));
        } else {
            onReady(() -> setUrl(url));
        }
    }

    /** Re-loads whatever was last given to {@link #setText} or {@link #setUrl}. */
    public void reload() {
        if (lastHtml != null) {
            setText(lastHtml);
        } else if (lastUrl != null) {
            setUrl(lastUrl);
        }
    }

    /**
     * Checks that the page answers, and restarts the engine if it does not. Call it before sending: the
     * answer may come at once.
     *
     * <p>Two half-dead states have been seen, and neither shows up anywhere else: an engine
     * whose renderer is gone keeps its window, runs no script and swallows every
     * {@code webview_navigate} without an error; and an engine whose message bridge is gone
     * keeps running the page — clicks, timers and console output all still happen inside it —
     * while nothing the page sends reaches Java any more. In both the event loop keeps pumping
     * and every call returns normally, so only an answer from the page proves anything.</p>
     */
    private void confirmAlive() {
        final int before = aliveTicks.get();
        getDisplay().timerExec(NAVIGATION_DEADLINE_MS, () -> {
            if (isDisposed()) {
                return;
            }
            if (aliveTicks.get() != before) {
                engineRestarts = 0;   // it answered: the cap counts consecutive failures
                return;
            }
            restartEngine();
        });
    }

    /**
     * Replaces a dead engine in place, keeping this composite and its API intact: bindings are
     * re-applied and the last content re-loaded, so callers hold on to the same object and need
     * no recovery code of their own.
     *
     * <p>The old engine is abandoned rather than closed: {@code webview_terminate} /
     * {@code webview_destroy} on an engine we no longer trust is the one call that can hang for
     * good, and WebView2 serialises environment creation per process, which would take every
     * later webview down with it. Its event-loop thread stays parked in {@code GetMessage} and
     * its window is hidden so the stale frame stops covering the new one.</p>
     */
    private void restartEngine() {
        if (isDisposed()) {
            return;
        }
        if (engineRestarts >= MAX_ENGINE_RESTARTS) {
            log.error("webview engine died {} times in a row — giving up on it", engineRestarts);
            List<Runnable> failed = new ArrayList<>(engineFailedListeners);
            engineFailedListeners.clear();
            for (Runnable listener : failed) {
                try {
                    listener.run();
                } catch (Exception e) {
                    log.error("engine-failed listener error", e);
                }
            }
            return;
        }
        engineRestarts++;
        log.warn("webview engine stopped answering: nothing landed in {} ms, {} signals since it"
                + " started, {} — restarting it, attempt {} of {}", NAVIGATION_DEADLINE_MS,
                aliveTicks.get(), widgetState(), engineRestarts, MAX_ENGINE_RESTARTS);

        hideDeadEngineWindows();
        final String html = lastHtml;
        final String url = lastUrl;
        initNativeWebview();
        onReady(() -> {
            if (html != null) {
                setText(html);
            } else if (url != null) {
                setUrl(url);
            }
        });
    }

    /**
     * Evaluates the given JavaScript expression (fire-and-forget).
     * {@link Webview#eval} already dispatches internally.
     */
    public void execute(String js) {
        if (webview != null) {
            webview.eval(js);
        }
    }

    /**
     * Pushes data into the widget by calling {@code window.__kit_data(channel, data)}.
     *
     * <p>The HTML page must define (or override the stub):
     * <pre>
     *   window.__kit_data = function(channel, data) {
     *       if (channel === 'update') render(data);
     *   };
     * </pre>
     *
     * <p>Safe to call before the webview is ready — deferred via {@link #onReady}.
     *
     * @param channel logical channel name (e.g. "init", "update")
     * @param json    JSON string to pass as the {@code data} argument
     */
    public void pushData(final String channel, final String json) {
        if (webviewReady && webview != null) {
            log.debug("pushData channel={} len={}", channel, json == null ? 0 : json.length());
            confirmAlive();
            webview.postJson("{\"channel\":" + GSON.toJson(channel) + ",\"data\":" + (json == null ? "null" : json) + "}");
        } else {
            log.debug("pushData channel={} deferred (webview not ready)", channel);
            onReady(() -> pushData(channel, json));
        }
    }

    /**
     * Registers a Java handler for a JS-side event.
     *
     * <p>JS calls {@code window.eventName(arg1, arg2, ...)} and this handler receives
     * the arguments as a {@code String[]} (all values coerced to strings).
     *
     * <p>Example:
     * <pre>
     *   webView.onEvent("dateSelected", args -&gt; handleDate(args[0]));
     *   // JS side: window.dateSelected("2024-12-25");
     * </pre>
     *
     * @param eventName JS function name to bind
     * @param handler   receives parsed arguments on the webview native thread
     */
    public void onEvent(final String eventName, final Consumer<String[]> handler) {
        log.debug("onEvent registered: {}", eventName);
        addBrowserFunction(eventName, req -> {
            handler.accept(new JsArguments(req).toArray());
            return "null";
        });
    }

    /**
     * Registers a Java function callable from JavaScript as {@code name(...)}.
     *
     * <p>May be called at any time, before the engine is up too. A page that is already open
     * may not see a function added later, the next one will.
     */
    public void addBrowserFunction(final String name, final Webview.BindHandler handler) {
        synchronized (binds) {
            binds.put(name, handler);
            if (bindsApplied) {
                Webview engine = webview;
                engine.dispatch(() -> engine.bind(name, handler));
            }
        }
    }

    /**
     * Unregisters a JavaScript function previously registered via {@link #addBrowserFunction}.
     */
    public void removeBrowserFunction(String name) {
        synchronized (binds) {
            binds.remove(name);
            if (bindsApplied) {
                Webview engine = webview;
                engine.dispatch(() -> engine.unbind(name));
            }
        }
    }

    /**
     * @return {@code true} once the native webview has started and is ready to receive commands.
     */
    public boolean isReady() {
        return webviewReady;
    }

    /**
     * @return {@code true} once an engine has started here at all — still {@code true} while a
     * dead one is being rebuilt, when {@link #isReady()} goes back to {@code false} for a moment.
     * A caller deciding that this machine has no working webview must ask this, not
     * {@code isReady()}, or a restart reads as a machine without WebView2.
     */
    public boolean hasStarted() {
        return engineStartedOnce;
    }

    /**
     * Registers a callback to run (on the SWT thread) once the webview is ready.
     * If already ready the callback fires immediately via {@code asyncExec}.
     */
    public void onReady(final Runnable callback) {
        if (webviewReady) {
            getDisplay().asyncExec(callback);
        } else {
            onReadyCallbacks.add(callback);
        }
    }

    /**
     * Registers a listener called (on the SWT thread) each time a page finishes loading.
     */
    public void addPageLoadedListener(Runnable listener) {
        onPageLoadedListeners.add(listener);
    }

    /**
     * Registers a listener called (on the SWT thread, once) when the engine has died and could
     * not be rebuilt. Whoever owns this composite should stop showing it and fall back — the
     * page will never come back on its own.
     */
    public void addEngineFailedListener(Runnable listener) {
        engineFailedListeners.add(listener);
    }

    /**
     * Asynchronously evaluates {@code script} and delivers the string result to
     * {@code resultCallback} on the SWT thread.
     *
     * @param script         JavaScript expression (its {@code String()} value is returned)
     * @param resultCallback consumer called with the result string on the SWT thread
     */
    public void evaluate(String script, final Consumer<String> resultCallback) {
        if (webview == null) {
            log.warn("evaluate() called before webview is available");
            return;
        }
        String id = String.valueOf(evalCounter.incrementAndGet());
        evaluations.put(id, resultCallback);
        webview.eval(
            "(function(){" +
            "  var r;" +
            "  try{ r = String((" + script + ")); }" +
            "  catch(e){ r = 'ERROR:' + e; }" +
            "  window.__kit_result('" + id + "', r);" +
            "})();"
        );
    }

    /**
     * The event-loop thread's state and top frames. A loop that has exited or is wedged in a
     * native call accepts dispatches and never runs them, which looks like a frozen page.
     */
    /** Is the engine's own child window still there and shown? A stale frame looks identical. */
    private String widgetState() {
        try {
            if (webview == null) {
                return "no engine";
            }
            long w = webview.getWidgetWindowPointer();
            if (w == 0) {
                return "widget handle 0 (engine window gone or native-handle API unavailable)";
            }
            WinDef.HWND h = new WinDef.HWND(new Pointer(w));
            return "widget=0x" + Long.toHexString(w)
                    + ", isWindow=" + User32.INSTANCE.IsWindow(h)
                    + ", visible=" + User32.INSTANCE.IsWindowVisible(h);
        } catch (Throwable t) {
            return "widget state unavailable: " + t;
        }
    }

    private String webviewThreadState() {
        Thread t = webviewThread;
        if (t == null) {
            return "not started";
        }
        StringBuilder sb = new StringBuilder(t.getState().toString());
        StackTraceElement[] frames = t.getStackTrace();
        for (int i = 0; i < frames.length && i < 5; i++) {
            sb.append("\n\tat ").append(frames[i]);
        }
        return sb.toString();
    }

    /**
     * Reproduces what webview's resize_widget() does internally in embedded mode:
     * MoveWindow(m_widget, 0, 0, w, h, TRUE) — guaranteed to send WM_SIZE to m_widget,
     * which triggers resize_webview() → put_Bounds().
     *
     * In standalone mode, webview owns m_window and handles WM_SIZE itself.
     * In embedded mode, m_window is our SWT composite — webview does NOT register
     * its WndProc on it, so resize_widget() is never called. We must call it manually.
     */
    private void resizeWidgetWindow(final int width, final int height) {
        if (webview == null || width <= 0 || height <= 0) return;
        try {
            // Ask the engine for its own window rather than picking one out of the HWND tree:
            // after a restart an abandoned engine's window is still a sibling, and visibility
            // cannot tell them apart — a live window under a hidden popup reports invisible too.
            long widget = webview.getWidgetWindowPointer();
            if (widget != 0) {
                User32.INSTANCE.MoveWindow(new WinDef.HWND(new Pointer(widget)),
                        0, 0, width, height, true);
                return;
            }
            final int[] resized = {0};
            forEachEngineWindow(new WinDef.HWND(new Pointer(handle)), w -> {
                User32.INSTANCE.MoveWindow(w, 0, 0, width, height, true);
                resized[0]++;
            });
            if (resized[0] == 0) {
                log.warn("resizeWidgetWindow: webview_widget not found in HWND tree");
            }
        } catch (Exception e) {
            log.error("resizeWidgetWindow failed: {}", e.getMessage());
        }
    }

    /** Hides the windows of engines we have abandoned, so their last frame stops covering ours. */
    private void hideDeadEngineWindows() {
        try {
            forEachEngineWindow(new WinDef.HWND(new Pointer(handle)), w -> User32.INSTANCE.ShowWindow(w, 0 /* SW_HIDE */));
        } catch (Exception e) {
            log.warn("could not hide the dead engine window: {}", e.getMessage());
        }
    }

    /** Calls {@code action} for every engine window ('webview_widget') under {@code hwnd}. */
    private void forEachEngineWindow(WinDef.HWND hwnd, Consumer<WinDef.HWND> action) {
        WinDef.HWND child = User32.INSTANCE.GetWindow(hwnd, new WinDef.DWORD(5 /* GW_CHILD */));
        while (child != null) {
            char[] buf = new char[256];
            User32.INSTANCE.GetClassName(child, buf, 256);
            if ("webview_widget".equals(new String(buf).trim())) {
                action.accept(child);
            } else {
                forEachEngineWindow(child, action);
            }
            child = User32.INSTANCE.GetWindow(child, new WinDef.DWORD(2 /* GW_HWNDNEXT */));
        }
    }

    /** Maps a console level onto slf4j. Anything unknown (console.trace, console.dir) reads as info. */
    private static void logFromPage(String level, String message) {
        if ("error".equals(level)) {
            jsLog.error(message);
        } else if ("warn".equals(level)) {
            jsLog.warn(message);
        } else if ("debug".equals(level)) {
            jsLog.debug(message);
        } else {
            jsLog.info(message);
        }
    }

    /**
     * Loads a resource file from the classpath (inside the JAR or build output).
     * Used to read JavaScript files like view-runtime.js.
     *
     * @param resourceName path relative to the classpath root (e.g., "webview/view-runtime.js")
     * @return file contents as a string, or null if not found
     */
    private String loadResourceFile(String resourceName) {
        try {
            ClassLoader cl = WebViewComposite.class.getClassLoader();
            InputStream is = cl.getResourceAsStream(resourceName);
            if (is == null) {
                log.warn("Resource not found: {}", resourceName);
                return null;
            }
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(is, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line).append("\n");
                }
            }
            return sb.toString();
        } catch (Exception e) {
            log.error("Failed to load resource: {}", resourceName, e);
            return null;
        }
    }
}
