package ua.wildwinner.cyankitty.web.component;

import com.google.gson.JsonParser;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.swt.widgets.Display;
import ua.wildwinner.cyankitty.web.WebViewComposite;
import ua.wildwinner.cyankitty.web.component.protocol.ComponentCodec;
import ua.wildwinner.cyankitty.web.component.protocol.ComponentMessage;
import ua.wildwinner.cyankitty.web.event.WebEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * State-driven adapter that connects a {@link WebViewComposite} to the
 * {@link WebViewComponent} contract.
 *
 * <h3>Threading</h3>
 * <ul>
 *   <li>{@code setState}/{@code patchState}/{@code dispatch} — safe to call from SWT thread;
 *       they forward to the webview thread internally via {@link WebViewComposite}.</li>
 *   <li>Action and event listeners are called on the <em>SWT thread</em> via
 *       {@code display.asyncExec}.</li>
 * </ul>
 *
 * @param <T> model type
 */
@Slf4j
public class WebViewAdapter<T> implements WebViewComponent<T> {

    /** JS → Java binding name (JS calls window.__kit_send(json)). */
    private static final String SEND_BINDING = "__kit_send";

    /** JS receive function name (Java calls window.__kit_receive(msg)). */
    private static final String RECEIVE_FN = "__kit_receive";

    private final WebViewComposite composite;
    private final StateProvider<T> stateProvider;
    private final Display display;
    private final ComponentCodec codec = new ComponentCodec();

    /** Action name → handler (single handler per action for simplicity). */
    private final Map<String, ActionHandler> actionHandlers = new LinkedHashMap<>();

    /** Event name → listeners list. */
    private final Map<String, List<WebEventListener>> eventListeners = new LinkedHashMap<>();

    public WebViewAdapter(WebViewComposite composite, StateProvider<T> stateProvider, Display display) {
        this.composite = composite;
        this.stateProvider = stateProvider;
        this.display = display;

        // Register single unified JS→Java channel
        composite.addBrowserFunction(SEND_BINDING, req -> {
            // req is a JSON array: first element is the message JSON string
            String msgJson = extractFirstStringArg(req);
            handleIncoming(msgJson);
            return "null";
        });

        log.info("WebViewAdapter initialised (binding={})", SEND_BINDING);
    }

    @Override
    public void setState(T model) {
        Object state = stateProvider.toState(model);
        send(ComponentMessage.state(state));
        log.info("WebViewAdapter.setState model={}", model.getClass().getSimpleName());
    }

    @Override
    public void patchState(Object diff) {
        send(ComponentMessage.patch(diff));
        log.debug("WebViewAdapter.patchState");
    }

    @Override
    public void dispatch(String action, Object payload) {
        send(ComponentMessage.command(action, payload));
        log.info("WebViewAdapter.dispatch command={}", action);
    }

    @Override
    public void addEventListener(String event, WebEventListener listener) {
        eventListeners.computeIfAbsent(event, k -> new ArrayList<>()).add(listener);
        log.debug("WebViewAdapter.addEventListener event={}", event);
    }

    @Override
    public void removeEventListener(String event, WebEventListener listener) {
        List<WebEventListener> list = eventListeners.get(event);
        if (list != null) {
            list.remove(listener);
        }
        log.debug("WebViewAdapter.removeEventListener event={}", event);
    }

    /**
     * Register a handler for a specific action dispatched from JS.
     * JS sends: {@code {type:"action", name:"pay_cash", payload:{...}}}
     */
    public void onAction(String action, ActionHandler handler) {
        actionHandlers.put(action, handler);
        log.debug("WebViewAdapter.onAction registered action={}", action);
    }

    private void send(ComponentMessage msg) {
        String json = codec.encode(msg);
        // execute() dispatches to webview thread internally
        composite.execute("if(window." + RECEIVE_FN + ")window." + RECEIVE_FN + "(" + json + ");");
    }

    private void handleIncoming(String json) {
        if (json == null || json.isEmpty()) return;
        try {
            ComponentMessage msg = codec.decode(json);
            log.debug("WebViewAdapter.handleIncoming type={} name={}", msg.getType(), msg.getName());

            switch (msg.getType()) {
                case action:
                    routeAction(msg);
                    break;
                case event:
                    routeEvent(msg);
                    break;
                default:
                    log.warn("WebViewAdapter: unexpected incoming type={}", msg.getType());
            }
        } catch (Exception e) {
            log.error("WebViewAdapter.handleIncoming error for json={}", json, e);
        }
    }

    private void routeAction(final ComponentMessage msg) {
        final ActionHandler handler = actionHandlers.get(msg.getName());
        if (handler != null) {
            display.asyncExec(() -> {
                try {
                    handler.handle(msg.getName(), msg.getPayload());
                } catch (Exception e) {
                    log.error("WebViewAdapter action handler error for action={}", msg.getName(), e);
                }
            });
        } else {
            log.warn("WebViewAdapter: no handler for action={}", msg.getName());
        }
    }

    private void routeEvent(final ComponentMessage msg) {
        final List<WebEventListener> list = eventListeners.get(msg.getName());
        if (list != null && !list.isEmpty()) {
            final WebEvent event = new WebEvent(msg.getName(), msg.getPayload());
            display.asyncExec(() -> {
                for (WebEventListener l : new ArrayList<>(list)) {
                    try {
                        l.handle(event);
                    } catch (Exception e) {
                        log.error("WebViewAdapter event listener error for event={}", msg.getName(), e);
                    }
                }
            });
        } else {
            log.debug("WebViewAdapter: no listeners for event={}", msg.getName());
        }
    }

    /**
     * Extracts the first string argument from the webview binding request JSON array.
     * Request format from webview binding: {@code ["<json-string>"]}
     */
    private static String extractFirstStringArg(String req) {
        if (req == null) return null;
        try {
            // req is like: ["{ \"type\": \"action\" ... }"]
            return new JsonParser().parse(req).getAsJsonArray().get(0).getAsString();
        } catch (Exception e) {
            // fallback: raw string
            return req;
        }
    }
}
