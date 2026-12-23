package ua.wildwinner.cyankitty.web.component.protocol;

import com.google.gson.JsonElement;

/**
 * Protocol message for the WebViewComponent bridge.
 *
 * Java→JS types: state, patch, command
 * JS→Java types: action, event
 */
public final class ComponentMessage {

    public enum Type { state, patch, command, action, event }

    private final Type type;
    private final String name;         // nullable (action/event/command only)
    private final Object payload;      // POJO for outgoing; JsonElement for incoming

    private ComponentMessage(Type type, String name, Object payload) {
        this.type = type;
        this.name = name;
        this.payload = payload;
    }

    // Factory methods — outgoing (Java → JS)
    public static ComponentMessage state(Object payload) {
        return new ComponentMessage(Type.state, null, payload);
    }

    public static ComponentMessage patch(Object diff) {
        return new ComponentMessage(Type.patch, null, diff);
    }

    public static ComponentMessage command(String name, Object payload) {
        return new ComponentMessage(Type.command, name, payload);
    }

    // Factory methods — incoming (JS → Java, decoded by codec)
    public static ComponentMessage incoming(Type type, String name, Object payload) {
        return new ComponentMessage(type, name, payload);
    }

    public Type getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public Object getPayload() {
        return payload;
    }

    @Override
    public String toString() {
        return "ComponentMessage{type=" + type + ", name=" + name + "}";
    }
}
