package ua.wildwinner.cyankitty.web.component;

/**
 * Converts a model object to a JSON-serialisable state object.
 *
 * Replaces {@code ContentProvider}: name reflects the React/Flux mental model.
 * Return a POJO, Map, or any type Gson can serialise.
 *
 * @param <T> model type
 */
public interface StateProvider<T> {
    /**
     * Converts a model object to a JSON-serialisable state.
     *
     * @param model model object
     * @return state object (POJO, Map, List, etc. — Gson will serialise)
     */
    Object toState(T model);
}
