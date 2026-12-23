package ua.wildwinner.cyankitty.web.component;

import ua.wildwinner.cyankitty.web.event.WebEvent;

/**
 * Listener for events emitted by the JavaScript view.
 *
 * Events differ from Actions in semantics: events are notifications
 * (state change, selection change) whereas actions are commands.
 */
public interface WebEventListener {
    /**
     * Handle an event from the JavaScript view.
     *
     * @param event event object containing name and payload
     */
    void handle(WebEvent event);
}
