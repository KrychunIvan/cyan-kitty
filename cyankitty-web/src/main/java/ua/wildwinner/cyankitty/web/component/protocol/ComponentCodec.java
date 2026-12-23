package ua.wildwinner.cyankitty.web.component.protocol;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.extern.slf4j.Slf4j;

/**
 * Gson-based codec for ComponentMessage encoding/decoding.
 */
@Slf4j
public class ComponentCodec {

    private static final Gson GSON = new Gson();
    private static final JsonParser PARSER = new JsonParser();

    /**
     * Encode outgoing message (Java → JS). Payload must be a Gson-serialisable POJO/Map/List.
     *
     * @param msg message to encode
     * @return JSON string ready to send to JavaScript
     */
    public String encode(ComponentMessage msg) {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", msg.getType().name());
        if (msg.getName() != null) {
            obj.addProperty("name", msg.getName());
        }
        if (msg.getPayload() != null) {
            obj.add("payload", GSON.toJsonTree(msg.getPayload()));
        }
        String json = GSON.toJson(obj);
        log.debug("ComponentCodec.encode type={} len={}", msg.getType(), json.length());
        return json;
    }

    /**
     * Decode incoming message (JS → Java).
     * Payload is returned as a raw {@link JsonElement} — callers use Gson to deserialise further.
     *
     * @param json JSON string from JavaScript
     * @return decoded ComponentMessage
     * @throws RuntimeException if decoding fails
     */
    public ComponentMessage decode(String json) {
        try {
            JsonObject obj = PARSER.parse(json).getAsJsonObject();
            ComponentMessage.Type type = ComponentMessage.Type.valueOf(obj.get("type").getAsString());
            String name = obj.has("name") && !obj.get("name").isJsonNull()
                    ? obj.get("name").getAsString() : null;
            JsonElement payload = obj.has("payload") ? obj.get("payload") : null;
            log.debug("ComponentCodec.decode type={} name={}", type, name);
            return ComponentMessage.incoming(type, name, payload);
        } catch (Exception e) {
            log.error("ComponentCodec.decode failed for: {}", json, e);
            throw new RuntimeException("ComponentCodec decode error", e);
        }
    }
}
