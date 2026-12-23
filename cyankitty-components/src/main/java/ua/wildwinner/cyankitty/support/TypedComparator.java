package ua.wildwinner.cyankitty.support;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiFunction;

/**
 * A flexible comparator that handles comparison of objects of different types.
 * Supports three modes for cross-type comparison:
 * - IGNORE: Different types are not compared (returns 0)
 * - BY_PRIORITY: Types are compared by registration order
 * - CUSTOM: User-defined rule for type comparison
 *
 * <p>Usage examples:
 * <pre>{@code
 * // For TreeViewer (hierarchy already defined)
 * TypedComparator.ignoreOtherTypes()
 *     .type(WaiterGainReportItem.class, (r1, r2) -> Integer.compare(r1.getTotal(), r2.getTotal()))
 *     .type(OrderWithDiscount.class, (d1, d2) -> Integer.compare(d1.getOrder().getTotal(), d2.getOrder().getTotal()))
 *
 * // For mixed lists (natural order by type)
 * TypedComparator.byTypePriority()
 *     .type(AdminUser.class, (a1, a2) -> a1.getName().compareTo(a2.getName()))
 *     .type(GuestUser.class, (g1, g2) -> g1.getName().compareTo(g2.getName()))
 *
 * // For complex scenarios (custom rules)
 * TypedComparator.custom((o1, o2) -> {
 *     if (o1 instanceof Employee && o2 instanceof Contract) return -1;
 *     if (o1 instanceof Contract && o2 instanceof Employee) return 1;
 *     return 0;
 * })
 *     .type(Employee.class, (e1, e2) -> Integer.compare(e1.getSalary(), e2.getSalary()))
 *     .type(Contract.class, (c1, c2) -> Integer.compare(c1.getRate(), c2.getRate()))
 * }</pre>
 *
 * @param <T> The type of objects being compared
 */
public class TypedComparator<T> implements Comparator<T> {

    /**
     * Mode for handling comparison of different types.
     */
    public enum CrossTypeMode {
        /**
         * IGNORE - Different types are not compared (returns 0).
         * Use for: TreeViewer where hierarchy is already defined.
         */
        IGNORE,

        /**
         * BY_PRIORITY - Types are compared by registration order.
         * First registered type has priority 0, second has priority 1, etc.
         * Use for: Mixed lists with natural ordering.
         */
        BY_PRIORITY,

        /**
         * CUSTOM - User-defined rule for type comparison.
         * Use for: Complex scenarios with special logic.
         */
        CUSTOM
    }

    private final CrossTypeMode mode;
    private final Map<Class<?>, Integer> typePriorities;
    private final Map<Class<?>, Comparator<T>> comparators;
    private final BiFunction<Object, Object, Integer> customTypeRule;

    /**
     * Creates a new TypedComparator with specified mode and custom rule.
     *
     * @param mode             The cross-type comparison mode
     * @param customTypeRule   Custom rule for CUSTOM mode (null for other modes)
     */
    private TypedComparator(CrossTypeMode mode, BiFunction<Object, Object, Integer> customTypeRule) {
        this.mode = mode;
        this.customTypeRule = customTypeRule;
        this.typePriorities = new LinkedHashMap<>();
        this.comparators = new LinkedHashMap<>();
    }

    // ===== Factory Methods =====

    /**
     * Creates a TypedComparator that ignores different types.
     * Different types are not compared (returns 0).
     *
     * @param <T> The type of objects being compared
     * @return A new TypedComparator with IGNORE mode
     */
    public static <T> TypedComparator<T> ignoreOtherTypes() {
        return new TypedComparator<>(CrossTypeMode.IGNORE, null);
    }

    /**
     * Creates a TypedComparator that compares types by priority.
     * Types are ordered by registration order (first registered has highest priority).
     *
     * @param <T> The type of objects being compared
     * @return A new TypedComparator with BY_PRIORITY mode
     */
    public static <T> TypedComparator<T> byTypePriority() {
        return new TypedComparator<>(CrossTypeMode.BY_PRIORITY, null);
    }

    /**
     * Creates a TypedComparator with a custom type comparison rule.
     *
     * @param <T>  The type of objects being compared
     * @param rule Function that compares two objects of potentially different types.
     *             Returns negative if o1 < o2, zero if equal, positive if o1 > o2.
     *             Return 0 to fall back to type-specific comparators.
     * @return A new TypedComparator with CUSTOM mode
     */
    public static <T> TypedComparator<T> custom(BiFunction<Object, Object, Integer> rule) {
        return new TypedComparator<>(CrossTypeMode.CUSTOM, rule);
    }

    // ===== Builder API =====

    /**
     * Registers a comparator for a specific type.
     *
     * @param <U>        The specific type being registered
     * @param clazz      The class token for the type
     * @param comparator The comparator to use for objects of this type
     * @return This TypedComparator for chaining
     */
    public <U extends T> TypedComparator<T> type(Class<U> clazz, Comparator<U> comparator) {
        int priority = typePriorities.size(); // Registration order = priority
        typePriorities.put(clazz, priority);
        comparators.put(clazz, (Comparator<T>) comparator);
        return this;
    }

    // ===== Core Logic =====

    /**
     * Compares two objects, handling both same-type and cross-type comparisons.
     *
     * @param o1 The first object to compare
     * @param o2 The second object to compare
     * @return A negative integer, zero, or a positive integer if o1 is less than,
     *         equal to, or greater than o2.
     */
    @Override
    public int compare(T o1, T o2) {
        Class<?> c1 = o1.getClass();
        Class<?> c2 = o2.getClass();
        boolean sameType = c1.equals(c2);

        // Phase 1: If different types, apply cross-type comparison mode
        if (!sameType) {
            int crossResult = compareCrossType(o1, o2);
            if (crossResult != 0) {
                return crossResult;
            }
        }

        // Phase 2: If same type (or cross-type returned 0), use type-specific comparator
        Comparator<T> cmp = comparators.get(c1);
        return cmp != null ? cmp.compare(o1, o2) : 0;
    }

    /**
     * Applies cross-type comparison logic based on the configured mode.
     *
     * @param o1 The first object
     * @param o2 The second object
     * @return Comparison result, or 0 if types should not be compared differently
     */
    private int compareCrossType(Object o1, Object o2) {
        switch (mode) {
            case IGNORE:
                // Don't compare different types
                return 0;

            case BY_PRIORITY:
                int p1 = typePriorities.getOrDefault(o1.getClass(), Integer.MAX_VALUE);
                int p2 = typePriorities.getOrDefault(o2.getClass(), Integer.MAX_VALUE);
                return Integer.compare(p1, p2);

            case CUSTOM:
                // Can return 0 to fall through to type-specific comparator
                return customTypeRule.apply(o1, o2);

            default:
                return 0;
        }
    }

    // ===== Getters =====

    /**
     * Gets the cross-type comparison mode.
     *
     * @return The current mode
     */
    public CrossTypeMode getMode() {
        return mode;
    }

    /**
     * Gets the type priority (lower priority = earlier in sorted order).
     * Only meaningful in BY_PRIORITY mode.
     *
     * @param clazz The class to get priority for
     * @return The priority, or Integer.MAX_VALUE if not registered
     */
    public int getTypePriority(Class<?> clazz) {
        return typePriorities.getOrDefault(clazz, Integer.MAX_VALUE);
    }
}
