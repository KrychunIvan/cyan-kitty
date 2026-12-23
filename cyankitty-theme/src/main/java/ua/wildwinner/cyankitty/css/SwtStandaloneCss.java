package ua.wildwinner.cyankitty.css;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.core.internal.registry.ExtensionRegistry;
import org.eclipse.core.internal.runtime.RuntimeLog;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.spi.RegistryContributor;
import org.eclipse.e4.ui.css.swt.engine.CSSSWTEngineImpl;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;

import java.io.IOException;
import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;

@Slf4j
public class SwtStandaloneCss {
    private static final String ENGINES = SwtStandaloneCss.class.getName();

    private static SwtStandaloneCss INSTANCE;

    static {
        try {
            INSTANCE = new SwtStandaloneCss();
        } catch (Exception e) {
            log.error("Init error", e);
        }
    }

    private final ExtensionRegistry registry;

    public SwtStandaloneCss() throws Exception {
        RuntimeLog.addLogListener((iStatus, message) -> {
            switch (iStatus.getCode()) {
                case IStatus.OK:
                case IStatus.INFO:
                    log.info(iStatus.getMessage());
                    break;
                case IStatus.WARNING:
                case IStatus.CANCEL:
                    log.warn(iStatus.getMessage());
                    break;
                case IStatus.ERROR:
                    log.error("Runtime error: {}. Message `{}`",
                            iStatus.getException() == null ? "`empty`" : iStatus.getException().getMessage(),
                            iStatus.getMessage(),
                            iStatus.getException());
                    break;
            }
        });
        registry = new ExtensionRegistry(new CustomRegistryStrategy(null, null), null, null);
        RegistryContributor dummyContributor = new RegistryContributor("", "", "", "");

        registry.addExtensionPoint("org.eclipse.e4.ui.css.core.elementProvider", dummyContributor,
                true, null, null, null);
        registry.addExtensionPoint("org.eclipse.e4.ui.css.core.propertyHandler", dummyContributor,
                true, null, null, null);

        registry.addContribution(SwtStandaloneCss.class.getResourceAsStream("plugin.xml"),
                dummyContributor, true, null, null, null);
    }

    static ExtensionRegistry getRegistry() {
        return INSTANCE.registry;
    }

    public static void applyStyle(Control composite, String rawCss) throws IOException {
        CSSSWTEngineImpl engine = getEngine(composite.getDisplay(), rawCss);
        engine.applyStyles(composite, true);

        // Styles can change fonts, and fonts change preferred sizes. If the subtree was
        // already laid out, widgets would keep the bounds measured with the old font (custom
        // widgets may even cache the measurement), so re-measure everything here: callers
        // must not be required to remember layout(true, true) after every restyle.
        if (composite instanceof Composite) {
            ((Composite) composite).layout(true, true);
        }
        composite.requestLayout();
    }

    /** One engine for a style sheet: parsing costs, and every engine creates fonts of its own. */
    private static CSSSWTEngineImpl getEngine(Display display, String rawCss) throws IOException {
        Map<String, CSSSWTEngineImpl> engines = (Map<String, CSSSWTEngineImpl>) display.getData(ENGINES);
        if (engines == null) {
            engines = new HashMap<>();
            display.setData(ENGINES, engines);
        }
        CSSSWTEngineImpl engine = engines.get(rawCss);
        if (engine == null) {
            engine = new StandaloneCssEngine(display);
            engine.setErrorHandler(e -> log.error("CSS engine error: {}", e.getMessage(), e));
            engine.parseStyleSheet(new StringReader(rawCss));
            engines.put(rawCss, engine);
        }

        return engine;
    }
}
