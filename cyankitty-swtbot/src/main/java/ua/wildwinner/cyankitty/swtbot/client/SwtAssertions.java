package ua.wildwinner.cyankitty.swtbot.client;

import java.util.List;
import java.util.function.Predicate;

/**
 * Assertions on the UI as it is now - no implicit waiting; precede a slow transition with
 * {@code locator.waitFor(ms)}.
 * <pre>
 *   assertThat(page.shell("Доставка")).isActive();
 *   assertThat(page.locator("Table").first()).hasItemCount(3);
 * </pre>
 */
public final class SwtAssertions {

    private SwtAssertions() {
    }

    public static LocatorAssertions assertThat(Locator locator) {
        return new LocatorAssertions(locator);
    }

    public static final class LocatorAssertions {

        private final Locator locator;

        private LocatorAssertions(Locator locator) {
            this.locator = locator;
        }

        public LocatorAssertions isVisible() {
            return check("to be visible", found -> !found.isEmpty());
        }

        public LocatorAssertions isHidden() {
            return check("to be hidden", List::isEmpty);
        }

        public LocatorAssertions hasCount(int count) {
            return check("to match " + count + " control(s)", found -> found.size() == count);
        }

        public LocatorAssertions isEnabled() {
            return checkOne("to be enabled", SwtNode::enabled);
        }

        public LocatorAssertions isDisabled() {
            return checkOne("to be disabled", node -> !node.enabled());
        }

        public LocatorAssertions isChecked() {
            return checkOne("to be checked", SwtNode::checked);
        }

        public LocatorAssertions isNotChecked() {
            return checkOne("to be unchecked", node -> !node.checked());
        }

        /** A shell is the active one. */
        public LocatorAssertions isActive() {
            return checkOne("to be the active shell", node -> node.flags.contains("active"));
        }

        public LocatorAssertions hasText(String text) {
            return checkOne("to have text \"" + text + "\"", node -> node.text.trim().equals(text));
        }

        public LocatorAssertions containsText(String part) {
            return checkOne("to contain text \"" + part + "\"", node -> node.text.contains(part));
        }

        public LocatorAssertions hasItemCount(int count) {
            return checkOne("to have " + count + " item(s)", node -> node.items.size() == count);
        }

        /** Some row/entry contains {@code part}. */
        public LocatorAssertions containsItem(String part) {
            return checkOne("to have an item containing \"" + part + "\"",
                    node -> node.items.stream().anyMatch(item -> item.contains(part)));
        }

        private LocatorAssertions checkOne(String expectation, Predicate<SwtNode> condition) {
            return check(expectation, found -> found.size() == 1 && condition.test(found.get(0)));
        }

        private LocatorAssertions check(String expectation, Predicate<List<SwtNode>> condition) {
            List<SwtNode> found = locator.resolve(locator.page().snapshot());
            if (!condition.test(found)) {
                throw new AssertionError("expected " + locator + " " + expectation + ", found " + found);
            }
            return this;
        }
    }
}
