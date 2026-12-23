package ua.wildwinner.cyankitty.dialog;

import lombok.extern.slf4j.Slf4j;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.nebula.cwt.svg.SvgDocument;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.notification.model.NotificationType;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.support.SelectionAdapterFactory;
import ua.wildwinner.cyankitty.svg.SvgDescription;
import ua.wildwinner.cyankitty.svg.SvgImageDescriptor;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * A question or a message in place of the native MessageBox. Takes its styles, SWT.OK, CANCEL, YES, NO and ICON_*,
 * and answers with the same codes. The main button is on the right: Yes, or OK when there is no Yes.
 */
@Slf4j
public class MessageDialog extends FormDialog {

    /** From the left to the right, the main one goes last. */
    private static final int[] ORDER = {SWT.CANCEL, SWT.NO, SWT.OK, SWT.YES};
    private static final int SECOND = 1000;

    private final int style;
    private final String message;
    /** Instead of "Yes", "No", "OK" and "Cancel", by the code of SWT. */
    private final Map<Integer, String> labels;
    private final int primaryCode;
    private final Map<Integer, SquareButton> buttons = new HashMap<>();
    private boolean irreversible;
    private int resultCode;
    /** Seconds before the buttons answer. */
    private int countdown;
    private boolean cancelAwake;

    public MessageDialog(Shell parentShell, int style, String message) {
        this(parentShell, style, null, message, Collections.emptyMap());
    }

    public MessageDialog(Shell parentShell, int style, String title, String message, Map<Integer, String> labels) {
        super(parentShell);
        this.style = (style & (SWT.OK | SWT.CANCEL | SWT.YES | SWT.NO)) == 0 ? style | SWT.OK : style;
        this.message = message == null ? "" : message;
        this.labels = labels;
        this.primaryCode = has(SWT.YES) ? SWT.YES : has(SWT.OK) ? SWT.OK : has(SWT.NO) ? SWT.NO : SWT.CANCEL;
        setTitle(title != null ? title : text(has(SWT.ICON_ERROR) ? "error"
                : has(SWT.ICON_WARNING) ? "warning" : has(SWT.ICON_QUESTION) ? "question" : "info"));
        resultCode = dismissCode();
    }

    private boolean has(int bit) {
        return (style & bit) != 0;
    }

    /** Esc never agrees to anything. */
    private int dismissCode() {
        return has(SWT.CANCEL) ? SWT.CANCEL : has(SWT.NO) || has(SWT.YES) ? SWT.NO : SWT.OK;
    }

    /** The main button is red: what it does cannot be taken back. */
    public void setIrreversible(boolean irreversible) {
        this.irreversible = irreversible;
    }

    /** To be read first: buttons, Enter and Esc answer only after so many seconds. */
    public void delayed(int seconds) {
        countdown = Math.max(0, seconds);
    }

    /** The same for the main button only. */
    public void delayedConfirm(int seconds) {
        delayed(seconds);
        cancelAwake = true;
    }

    public int getResultCode() {
        return resultCode;
    }

    /** The code of the pressed button. */
    public int openAndGetCode() {
        open();

        return resultCode;
    }

    @Override
    protected int getWidth() {
        Composite footer = (Composite) buttonBar;

        return Math.max(Styles.pixels("message-width"), footer.computeSize(SWT.DEFAULT, SWT.DEFAULT).x); // own captions may be long
    }

    @Override
    protected void createInputs(Composite area) {
        String severity = severity();
        if (severity != null) {
            WidgetElement.setCSSClass(title, "title title-" + severity);
            if (Styles.pixels("dialog-sign") > 0) {
                addSign(severity);
            }
        }
        createText(area, message);
    }

    private String severity() {
        return has(SWT.ICON_ERROR) ? "error" : has(SWT.ICON_WARNING) ? "warning" : null;
    }

    private void addSign(String severity) {
        Composite header = title.getParent();
        Label sign = new Label(header, SWT.NONE);
        Image image = sign(severity, Styles.pixels("dialog-sign"));
        sign.setImage(image);
        sign.addListener(SWT.Dispose, e -> image.dispose());
        sign.moveAbove(title);
        header.setLayout(new GridLayout(2, false));
        title.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
    }

    /** The white one of the notifications, in the colour of the title. */
    private Image sign(String severity, int size) {
        boolean error = severity.equals("error");
        NotificationType type = error ? NotificationType.ERROR : NotificationType.WARNING;
        RGB color = Styles.color(error ? "color.dialog-danger" : "color.dialog-warning-text").getRGB();
        ImageData data = new SvgImageDescriptor(SvgDescription.builder()
                .svgDocument(SvgDocument.load(getClass().getResourceAsStream(type.getStyle().getSvgIconPath())))
                .iconSize(new Point(size, size))
                .build()).getImageData(color);

        return new Image(getShell().getDisplay(), data);
    }

    @Override
    protected void createFooterButtons(Composite footer) {
        for (int code : ORDER) {
            if (has(code) && code != primaryCode) {
                createResultButton(footer, code);
            }
        }
        createResultButton(footer, primaryCode);
        if (irreversible) {
            WidgetElement.setCSSClass(buttons.get(primaryCode), "primary irreversible");
        } else if (severity() != null) {
            WidgetElement.setCSSClass(buttons.get(primaryCode), "primary primary-" + severity());
        }
        if (countdown > 0) {
            buttons.forEach((code, button) -> button.setEnabled(cancelAwake && code != primaryCode));
            tick();
        }
    }

    private void createResultButton(Composite footer, int code) {
        SquareButton button = createFooterButton(footer, -code, label(code), code == primaryCode);
        button.addSelectionListener(SelectionAdapterFactory.create(e -> finish(code)));
        buttons.put(code, button);
    }

    private String label(int code) {
        return labels.getOrDefault(code, text(code == SWT.YES ? "yes" : code == SWT.NO ? "no" : code == SWT.OK ? "ok" : "cancel"));
    }

    @Override
    public void create() {
        super.create();
        SquareButton primary = buttons.get(primaryCode);
        if (primary.isEnabled()) {
            primary.setFocus();
        }
    }

    private void tick() {
        SquareButton primary = buttons.get(primaryCode);
        if (primary.isDisposed()) {
            return;
        }
        primary.setText(label(primaryCode) + (countdown == 0 ? "" : " (" + countdown + ")"));
        if (countdown == 0) {
            buttons.values().forEach(button -> button.setEnabled(true));
        } else {
            primary.getDisplay().timerExec(SECOND, () -> {
                countdown--;
                tick();
            });
        }
    }

    @Override
    protected void escapePressed() {
        if (countdown > 0 && !cancelAwake) {
            return;
        }
        log.info("Esc in \"{}\"", getAddingTitle());
        resultCode = dismissCode();
        close();
    }

    @Override
    protected void enterPressed() {
        if (countdown == 0) {
            log.info("Enter = \"{}\" in \"{}\"", label(primaryCode), getAddingTitle());
            finish(primaryCode);
        }
    }

    private void finish(int code) {
        resultCode = code;
        setReturnCode(OK);
        close();
    }
}
