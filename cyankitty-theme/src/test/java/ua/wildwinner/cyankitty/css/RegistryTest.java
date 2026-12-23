package ua.wildwinner.cyankitty.css;

import org.eclipse.core.runtime.RegistryFactory;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RegistryTest {

    /** The default registry can be set once in a program, and the engine of the old modern-ui does it. */
    @Test
    void theDefaultRegistryIsLeftToOthers() throws Exception {
        Display display = new Display();
        Shell shell = new Shell(display);
        Label label = new Label(shell, SWT.NONE);
        SwtStandaloneCss.applyStyle(shell, "Label { color: #FF0000; }");
        RegistryFactory.setDefaultRegistryProvider(() -> null);
        SwtStandaloneCss.applyStyle(shell, "Label { color: #0000FF; }");
        assertEquals(new RGB(0, 0, 255), label.getForeground().getRGB());
        display.dispose();
    }
}
