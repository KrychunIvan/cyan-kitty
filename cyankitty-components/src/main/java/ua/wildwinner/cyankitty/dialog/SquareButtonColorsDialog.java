package ua.wildwinner.cyankitty.dialog;

import lombok.Getter;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;

/** The four colours of a button: the fill above and below, the border, the font. */
public class SquareButtonColorsDialog extends FormDialog {

    private static final String[] NAMES = {"color-top", "color-bottom", "color-border", "color-font"};

    private final ColorInput[] inputs = new ColorInput[NAMES.length];
    @Getter
    private final RGB[] colors;

    public SquareButtonColorsDialog(Shell parentShell, RGB[] colors) {
        super(parentShell);
        setTitle(text("button-colors"));
        this.colors = colors.clone();
    }

    @Override
    protected void createInputs(Composite area) {
        for (int i = 0; i < inputs.length; i++) {
            inputs[i] = createColorInput(area, text(NAMES[i]), colors[i]);
        }
    }

    @Override
    protected void fillOutputObject() {
        for (int i = 0; i < inputs.length; i++) {
            colors[i] = inputs[i].getRgb();
        }
    }
}
