package ua.wildwinner.cyankitty.gallery;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Shell;
import ua.wildwinner.cyankitty.squarebutton.SquareButton;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.web.WebTable;
import ua.wildwinner.cyankitty.web.WebTableColumn;

import java.util.*;
import java.util.function.Consumer;

/** A {@link WebTable} with everything it can: branches, sorting, ticks, a price edited in its place, remarks. */
class MenuShell {

    private static class Dish {
        final String name;
        Double price;
        Boolean stopped;
        final List<Dish> dishes = new ArrayList<>();

        Dish(String name, Double price, Boolean stopped) {
            this.name = name;
            this.price = price;
            this.stopped = stopped;
        }
    }

    private final Shell shell;

    MenuShell(Shell parent, Consumer<String> chosen) {
        shell = new Shell(parent, SWT.SHELL_TRIM);
        shell.setText("Menu");
        shell.setLayout(new GridLayout());
        WebTable<Dish> table = new WebTable<>(shell);
        table.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        table.addColumn("Name", dish -> dish.name).sortBy(Comparator.comparing(dish -> dish.name));
        WebTableColumn<Dish> price = table.addColumn("Price", dish -> dish.price == null ? null : String.format(Locale.ROOT, "%.2f", dish.price));
        price.width(6).right().sortBy(Comparator.comparing(dish -> dish.price == null ? 0 : dish.price)).onEdit((dish, text) -> {
            try {
                dish.price = Double.valueOf(text.replace(',', '.'));
                return null;
            } catch (NumberFormatException e) {
                return "The price is a number, like 130.00";
            }
        });
        table.addCheckColumn("Stop", dish -> dish.stopped, (dish, stopped) -> dish.stopped = stopped).width(4);
        table.addColumn("Kitchen", dish -> dish.price == null ? null : dish.price > 400 ? "not chosen" : "Grill").width(10).optional()
                .style(dish -> dish.price != null && dish.price > 400 ? "danger" : "muted");
        table.setChildren(dish -> dish.dishes);
        table.setRowStyle(dish -> dish.price == null ? "group" : null);
        List<Dish> menu = new ArrayList<>();
        for (String group : new String[]{"Salads", "Steaks", "Desserts"}) {
            Dish branch = new Dish(group, null, null);
            for (int i = 1; i <= 40; i++) {
                branch.dishes.add(new Dish(group + ", dish " + i, 60.0 + 10 * i, i % 5 == 0));
            }
            menu.add(branch);
        }
        table.setInput(menu);
        table.expandAll();
        table.addSelectionListener(dish -> chosen.accept(dish.name));

        SquareButton close = new SquareButton(shell, SWT.NONE);
        close.setText("Close the menu");
        close.addListener(SWT.Selection, e -> shell.getDisplay().asyncExec(shell::close));
        Styles.apply(shell);
        shell.setSize(parent.getSize().x * 3 / 4, 12 * Styles.pixels("row"));
    }

    void open() {
        shell.open();
    }
}
