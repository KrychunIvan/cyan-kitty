package ua.wildwinner.cyankitty.gallery;

import org.eclipse.jface.viewers.*;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.web.WebTableViewer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** A {@link WebTableViewer} with the label provider of a table of JFace: images, colours, rows of several lines, a menu. */
class BillShell {

    private static class Labels extends LabelProvider implements ITableLabelProvider, ITableColorProvider {
        private final Color weighted = new Color(Display.getCurrent(), 255, 244, 190);
        private final Image sent = new Image(Display.getCurrent(), 16, 16);

        Labels() {
            GC gc = new GC(sent);
            gc.setBackground(Styles.color("color-accent"));
            gc.fillRectangle(0, 0, 16, 16);
            gc.dispose();
        }

        @Override
        public String getColumnText(Object line, int column) {
            return ((String[]) line)[column];
        }

        @Override
        public Image getColumnImage(Object line, int column) {
            return column == 0 && !((String[]) line)[0].contains("\n") ? sent : null;
        }

        @Override
        public Color getBackground(Object line, int column) {
            return ((String[]) line)[1].contains(".") ? weighted : null;
        }

        @Override
        public Color getForeground(Object line, int column) {
            return null;
        }

        @Override
        public void dispose() {
            weighted.dispose();
            sent.dispose();
        }
    }

    private final Shell shell;

    BillShell(Shell parent, Consumer<String> said) {
        shell = new Shell(parent, SWT.SHELL_TRIM);
        shell.setText("Bill");
        shell.setLayout(new GridLayout());
        WebTableViewer viewer = new WebTableViewer(shell);
        viewer.getTable().setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        viewer.getTable().setWrap(true);
        viewer.setContentProvider(ArrayContentProvider.getInstance());
        viewer.setLabelProvider(new Labels());
        viewer.addColumn("Dish");
        viewer.addColumn("Count").width(5).center();
        viewer.addColumn("Sum").width(6).right();
        List<String[]> lines = new ArrayList<>(Arrays.asList(
                new String[]{"Borsch", "2", "240.00"},
                new String[]{"Steak\nmedium rare\nno onion", "1", "560.00"},
                new String[]{"Trout by weight", "0.35", "315.00"},
                new String[]{"Bread", "4", "40.00"}));
        viewer.setInput(lines);
        viewer.addSelectionChangedListener(e -> said.accept(e.getSelection().isEmpty() ? "nothing"
                : ((String[]) viewer.getStructuredSelection().getFirstElement())[0]));

        Menu menu = new Menu(viewer.getControl());
        MenuItem remove = new MenuItem(menu, SWT.NONE);
        remove.setText("Remove");
        remove.addListener(SWT.Selection, e -> {
            lines.remove(viewer.getStructuredSelection().getFirstElement());
            viewer.refresh();
        });
        viewer.getTable().setMenu(menu);

        SquareButton close = new SquareButton(shell, SWT.NONE);
        close.setText("Close the bill");
        close.addListener(SWT.Selection, e -> shell.getDisplay().asyncExec(shell::close));
        Styles.apply(shell);
        shell.setSize(parent.getSize().x / 2, 8 * Styles.pixels("row"));
    }

    void open() {
        shell.open();
    }
}
