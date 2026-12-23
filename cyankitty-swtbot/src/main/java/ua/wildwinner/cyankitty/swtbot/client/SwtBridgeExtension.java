package ua.wildwinner.cyankitty.swtbot.client;

import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.TestWatcher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * JUnit 5 glue for UI scenarios against a running app:
 * <pre>
 *   &#64;ExtendWith(SwtBridgeExtension.class)
 *   class LoginScenario {
 *       &#64;Test void login(SwtPage page) { ... }
 *   }
 * </pre>
 * Fails the class up front when the bridge is down, injects {@link SwtPage}, and on a failed test
 * leaves {@code build/ui-test-results/<Class>.<method>.png} + {@code .txt} (the widget tree) - the
 * trace to look at first.
 */
public class SwtBridgeExtension implements BeforeAllCallback, ParameterResolver, TestWatcher {

    private static final Path RESULTS = Paths.get("build", "ui-test-results");

    @Override
    public void beforeAll(ExtensionContext context) {
        SwtPage.connect().get("/info");
    }

    @Override
    public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
        return parameter.getParameter().getType() == SwtPage.class;
    }

    @Override
    public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
        return SwtPage.connect();
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        String name = context.getRequiredTestClass().getSimpleName() + "." + context.getRequiredTestMethod().getName();
        SwtPage page = SwtPage.connect();
        try {
            Files.createDirectories(RESULTS);
            page.screenshot(RESULTS.resolve(name + ".png"));
            Files.write(RESULTS.resolve(name + ".txt"), page.widgets().getBytes(StandardCharsets.UTF_8));
        } catch (IOException | SwtBridgeException e) {
            cause.addSuppressed(e);
        }
    }
}
