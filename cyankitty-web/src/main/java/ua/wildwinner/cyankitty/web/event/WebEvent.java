package ua.wildwinner.cyankitty.web.event;

import com.google.gson.Gson;
import com.google.gson.JsonElement;

/**
 * Event object representing a message from JavaScript.
 *
 * <p>Analogous to {@code org.eclipse.swt.widgets.Event}.</p>
 */
public class WebEvent {

    private final String name;
    private final Object payload;

    /**
     * Creates an event.
     *
     * @param name event name (e.g., "itemClick")
     * @param payload event data (JsonElement from Gson decoder)
     */
    public WebEvent(String name, Object payload) {
        this.name = name;
        this.payload = payload;
    }

    /** Event name. */
    public String getName() {
        return name;
    }

    /** Event payload (JsonElement). */
    public Object getPayload() {
        return payload;
    }

    /**
     * Deserializes payload to a typed object.
     *
     * <p>Convenience method for converting JsonElement payload to a specific type.</p>
     *
     * @param <U> target type
     * @param type target class
     * @return deserialized payload object
     */
    public <U> U getPayload(Class<U> type) {
        Gson gson = new Gson();
        return gson.fromJson((JsonElement) payload, type);
    }

    @Override
    public String toString() {
        return "WebEvent{" +
                "name='" + name + '\'' +
                ", payloadType=" + (payload == null ? "null" : payload.getClass().getSimpleName()) +
                '}';
    }
}
