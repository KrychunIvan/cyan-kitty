package ua.wildwinner.cyankitty.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

/** What a page passed to a function of the program: a JSON array, every value as a text. */
class JsArguments {

    private final JsonArray values;

    JsArguments(String request) {
        values = request == null || request.trim().isEmpty() ? new JsonArray() : new JsonParser().parse(request).getAsJsonArray();
    }

    /** An empty text when there is no such argument. */
    String get(int index) {
        return index < values.size() ? text(values.get(index)) : "";
    }

    String[] toArray() {
        String[] texts = new String[values.size()];
        for (int i = 0; i < texts.length; i++) {
            texts[i] = get(i);
        }

        return texts;
    }

    private String text(JsonElement value) {
        return value.isJsonPrimitive() ? value.getAsString() : value.toString();
    }
}
