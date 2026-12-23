package ua.wildwinner.cyankitty.web.component;

/**
 * State-driven UI component backed by a web view (React/Flux style).
 *
 * Replaces {@code WebViewer} (JFace Viewer subclass). Instead of content providers
 * and selections, this component exposes three primitives:
 * <ul>
 *   <li>State — full or partial state sent to JS as JSON</li>
 *   <li>Actions — JS-initiated operations routed to handlers</li>
 *   <li>Events — JS-initiated notifications routed to listeners</li>
 * </ul>
 *
 * @param <T> model type
 */
public interface WebViewComponent<T> {

    /** Replace the entire JS state with the serialised form of {@code model}. */
    void setState(T model);

    /** Merge {@code diff} into the JS state (Object.assign semantics on JS side). */
    void patchState(Object diff);

    /**
     * Send a command to the JS view (Java-initiated operation).
     * JS receives {@code {type:"command", name, payload}}.
     */
    void dispatch(String action, Object payload);

    /** Register a listener for events emitted by JS ({@code {type:"event", name, payload}}). */
    void addEventListener(String event, WebEventListener listener);

    /** Unregister a previously added event listener. */
    void removeEventListener(String event, WebEventListener listener);
}
