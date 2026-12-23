package ua.wildwinner.cyankitty.web.component;

/**
 * Handles an action dispatched from JavaScript.
 *
 * Actions are JS-initiated operations (button clicks, form submits).
 * The payload type depends on the action — callers cast or use Gson to deserialise.
 */
public interface ActionHandler {
    /**
     * Handle an action from JavaScript.
     *
     * @param action action name (e.g. "pay_cash", "select_item")
     * @param payload raw payload (JsonElement from Gson decode, may be null)
     */
    void handle(String action, Object payload);
}
