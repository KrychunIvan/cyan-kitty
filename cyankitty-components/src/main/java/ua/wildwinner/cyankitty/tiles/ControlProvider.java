package ua.wildwinner.cyankitty.tiles;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

public interface ControlProvider<C extends Control> {
    C createControl(Composite parent, Object data);
}
