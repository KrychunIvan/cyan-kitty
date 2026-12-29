package ua.wildwinner.cyankitty.tiles;

import org.eclipse.jface.viewers.*;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StackLayout;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Widget;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.support.FormDataUtils;
import ua.wildwinner.cyankitty.theme.Styles;

import java.util.*;

/**
 * Lays controls out as tiles, by rows and pages. Any control will do; the texts of the label provider go to buttons,
 * others show their data themselves.
 */
public class TilesViewer<C extends Control> extends Viewer {
    private Composite parent;
    private Composite container;

    private Object input = null;
    private IStructuredContentProvider contentProvider;
    private ControlProvider<? extends C> controlProvider;
    private ILabelProvider labelProvider;

    private StackLayout stackLayout;

    protected List<Composite> subPanels = new ArrayList<>();
    private List<C> controls = new ArrayList<>();

    private int fingerSize = Styles.pixels("tile");
    private int padding = Styles.pixels("gap");
    private int rowCount = 5;

    private int WIDTH;
    private int HEIGHT;

    public TilesViewer(Composite parent, int style) {
        this.parent = parent;
        container = new Composite(parent, style | SWT.DOUBLE_BUFFERED);
        container.setLayoutData(FormDataUtils.fillData());
        stackLayout = new StackLayout();
        container.setLayout(stackLayout);
        parent.addListener(SWT.Resize, event -> {
            Point size = parent.getSize();
            WIDTH = size.x;
            HEIGHT = size.y;

            if (input != null) {
                subPanels.forEach(Widget::dispose);
                subPanels.clear();
                subPanels = createTabs();
                //prev selection?
                if (!subPanels.isEmpty()) {
                    setSelectionIndex(0);
                }
            }
        });
    }

    public void setPadding(int padding) {
        this.padding = padding;
    }

    public void setRowCount(int rowCount) {
        this.rowCount = rowCount;
    }

    public void setInput(Object input) {
        if (container == null || container.isDisposed()) {
            throw new IllegalStateException("Need an underlying widget to be able to set the input.");
        }
        if (contentProvider == null) {
            throw new IllegalStateException("Must have a content provider assigned before the setInput method is called.");
        }
        // call input hook
        Object oldInput = getInput();
        this.contentProvider.inputChanged(this, oldInput, input);
        this.input = input;
        this.inputChanged(this.input, oldInput);
    }

    @Override
    public void setSelection(ISelection selection, boolean reveal) {
        Control control = getControl();
        if (control == null || control.isDisposed()) {
            return;
        }
        setSelectionToWidget(selection, reveal);
        ISelection sel = getSelection();
        fireSelectionChanged(new SelectionChangedEvent(this, sel));
    }

    protected void setSelectionToWidget(Composite tab, boolean reveal) {
        stackLayout.topControl = tab;
        if (reveal) {
            container.setRedraw(false);
            container.layout();
            container.setRedraw(true);
        }
    }

    protected void setSelectionToWidget(ISelection selection, boolean reveal) {
        if (selection instanceof IStructuredSelection) {
            setSelectionToWidget((Composite) ((IStructuredSelection) selection).getFirstElement(), reveal);
        } else {
            setSelectionToWidget((Composite) null, reveal);
        }
    }

    public void setSelectionIndex(int index) {
        if (index < 0) {
            throw new IllegalStateException("Selection index can't be negative");
        }
        if (index >= subPanels.size()) {
            throw new IllegalStateException("Selection index greater than sub panels length");
        }

        Composite tab = subPanels.get(index);
        StructuredSelection selection = new StructuredSelection(tab);
        setSelection(selection, true);
//        fireSelectionChanged(new SelectionChangedEvent(this, selection));
    }

    public int getSelectionIndex() {
        if (stackLayout.topControl == null) {
            return -1;
        }
        return subPanels.indexOf(((Composite) stackLayout.topControl));
    }

    public int getItemCount() {
        return subPanels.size();
    }

    protected void inputChanged(Object input, Object oldInput) {
        subPanels.forEach(Widget::dispose);
        subPanels = createTabs();

        checkEmpty();
        setSelectionIndex(0);
    }

    protected void checkEmpty() {
        if (subPanels.isEmpty()) {
            subPanels.add(new Composite(container, SWT.NONE));
        }
    }

    protected List<Composite> createTabs() {
        List<Composite> list = new ArrayList<>();
        int rowsCount = 0;
        container.setBackground(parent.getBackground());
        List<List<Control>> tempRows = buildRows();
        while (!tempRows.isEmpty()) {
            Composite tab = new Composite(container, SWT.DOUBLE_BUFFERED);
            tab.setBackground(parent.getBackground());
            FillLayout layout = new FillLayout();
            layout.type = SWT.VERTICAL;
            layout.marginHeight = 0;
            layout.marginWidth = 0;
            layout.spacing = padding;

            tab.setLayout(layout);

            List<Composite> rows = new ArrayList<>();
            for (int i = 0, tempRowsSize = tempRows.size(); i < tempRowsSize; i++) {
                List<Control> row = tempRows.remove(0);
                rows.add(layoutRow(row));
                if (++rowsCount == this.rowCount) {
                    rowsCount = 0;
                    break;
                }
            }
            rows.forEach(row -> row.setParent(tab));
            tab.layout();
            list.add(tab);
        }
        return list;
    }

    private Composite layoutRow(List<Control> buttons) {
        Composite row = new Composite(container, SWT.DOUBLE_BUFFERED);
        row.setBackground(parent.getBackground());
        FillLayout layout = new FillLayout();
        layout.spacing = padding;
        row.setLayout(layout);

        buttons.forEach(button -> button.setParent(row));
        row.layout();

        return row;
    }

    private List<List<Control>> buildRows() {
        int maxWidthOfCurrentRow = 0;
        int rowsCount = 0;
        List<List<Control>> rows = new ArrayList<>();
        List<C> created = new ArrayList<>();
        rows.add(new ArrayList<>());
        List<Control> buttons = rows.get(rowsCount);
        for (Object inputItem : contentProvider.getElements(input)) {
            C button = controlProvider.createControl(container, inputItem);
            created.add(button);
            if (button instanceof SquareButton) {
                setText((SquareButton) button, labelProvider.getText(inputItem));
            }
            buttons.add(button);
            int buttonTextWidth = Math.max(getWidth(button), fingerSize);
            int maxWidthTemp = maxWidthOfCurrentRow;
            if (maxWidthOfCurrentRow < buttonTextWidth) {
                maxWidthOfCurrentRow = buttonTextWidth;
            }
            button.setSize(maxWidthOfCurrentRow, fingerSize);
            if (WIDTH - ((buttons.size() + 2) * padding) < buttons.size() * maxWidthOfCurrentRow) {
                rows.add(new ArrayList<>());
                buttons.remove(button);
                resize(buttons, maxWidthTemp);
                buttons = rows.get(++rowsCount);
                buttons.add(button);
            }
        }
        resize(buttons, maxWidthOfCurrentRow);
        rows.removeIf(List::isEmpty);

        controls = created;

        return rows;
    }

    private void setText(SquareButton button, String text) {
        button.setText(smartString(button, text));
    }

    private int getWidth(Control control) {
        return control instanceof SquareButton ? Math.max(getTextWidth((SquareButton) control), ((SquareButton) control).getMinSize().x)
                : control.computeSize(SWT.DEFAULT, SWT.DEFAULT).x;
    }

    private String smartString(SquareButton button, String text) {
        int width = getTextSize(button, text).x;
//        if (alignment == SWT.FILL) {
//            width = getTextSize(s).x;
//        } else {
//            width = widthMath(getTextSize(s).x);
//        }
        if (width > WIDTH * 0.3) {//|| (alignment == SWT.BALLOON && width > WIDTH / columnCount)) {
            return splitStringByCharCountByWords(text);
        }
        return text;
    }

    private String splitStringByCharCountByWords(String s) {
        String[] strings = s.split(" ");
        int length = s.length() / 2 + 2;
        int[] stringsLength = new int[strings.length];
        for (int i = 0; i < strings.length; i++) {
            stringsLength[i] = strings[i].length();
        }
        StringBuilder temp = new StringBuilder();
        int tempInt = 0;
        for (int i = 0; i < strings.length; i++) {
            if (tempInt + stringsLength[i] + 1 <= length) {
                temp.append(strings[i]).append(" ");
                tempInt += stringsLength[i] + 1;
            } else {
                if (tempInt < Arrays.stream((Arrays.copyOfRange(stringsLength, i, stringsLength.length)))
                        .map(j -> j + 1).sum()) {
                    temp.append(strings[i]).append(" ");
                    tempInt += stringsLength[i] + 1;
                    continue;
                }
                temp.deleteCharAt(temp.length() - 1);
                temp.append("\n");
                String restString = String.join(" ", Arrays.copyOfRange(strings, i, strings.length));
                temp.append(restString);
                break;
            }
        }
        if (!temp.toString().contains("\n")) {
            temp = new StringBuilder();
            tempInt = 0;
            for (int i = strings.length - 1; i >= 0; i--) {
                if (tempInt + stringsLength[i] <= length + 1 || temp.length() == 0) {
                    temp.insert(0, strings[i]).insert(0, " ");
                    tempInt += stringsLength[i] + 1;
                } else {
                    temp.deleteCharAt(0).insert(0, "\n");
                    String restString = i == 0 ? strings[0] :
                            String.join(" ", Arrays.copyOfRange(strings, 0, i));
                    temp.insert(0, restString);
                    break;
                }
            }
        }
        return temp.toString();
    }

    private void resize(List<Control> buttons, int newMaxWidth) {
        buttons.forEach(button -> button.setSize(newMaxWidth, fingerSize));
    }

    private int getTextWidth(SquareButton button) {
        return getTextSize(button).x;
    }

    private Point getTextSize(SquareButton button) {
        GC gc = new GC(button);
        gc.setAdvanced(false);
        gc.setFont(button.getFont());
        Point size = gc.textExtent(button.getText());
        gc.dispose();

        return size;
    }

    private Point getTextSize(SquareButton button, String text) {
        GC gc = new GC(button);
        gc.setFont(button.getFont());
        Point size = gc.textExtent(text);
        gc.dispose();

        return size;
    }

    public List<C> getControls() {
        return Collections.unmodifiableList(controls);
    }

    @Override
    public Control getControl() {
        return parent;
    }

    @Override
    public Object getInput() {
        return input;
    }

    @Override
    public ISelection getSelection() {
        if (stackLayout.topControl == null) {
            return StructuredSelection.EMPTY;
        }
        return new StructuredSelection(stackLayout.topControl);
    }

    public void refresh() {
        int keep = getSelectionIndex();
        if (keep < 0) {
            keep = 0;
        }

        container.setRedraw(false);
        try {
            subPanels.forEach(Widget::dispose);
            subPanels.clear();

            subPanels = createTabs();
            checkEmpty();

            if (keep >= subPanels.size()) keep = subPanels.size() - 1;
            setSelectionIndex(keep);
        } finally {
            container.layout(true, true);
            container.setRedraw(true);
        }
    }

    public void setContentProvider(IStructuredContentProvider provider) {
        this.contentProvider = provider;
    }

    public void setControlProvider(ControlProvider<? extends C> controlProvider) {
        this.controlProvider = controlProvider;
    }

    public void setLabelProvider(ILabelProvider labelProvider) {
        this.labelProvider = labelProvider;
    }
}
