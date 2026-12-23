package ua.wildwinner.cyankitty.tiles;

import org.eclipse.swt.widgets.Composite;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;

public interface ControlProvider {
    SquareButton createControl(Composite parent, Object data);
}
