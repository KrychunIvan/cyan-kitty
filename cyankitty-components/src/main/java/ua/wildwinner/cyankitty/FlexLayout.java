package ua.wildwinner.cyankitty;

import ua.wildwinner.cyankitty.flex.FlexDirection;
import ua.wildwinner.cyankitty.flex.FlexWrap;

/**
 * Top-level convenience alias for {@link ua.wildwinner.cyankitty.flex.FlexLayout}.
 */
public class FlexLayout extends ua.wildwinner.cyankitty.flex.FlexLayout {

    public FlexLayout() {
        super();
    }

    public static FlexLayout row() {
        FlexLayout l = new FlexLayout();
        l.direction(FlexDirection.ROW);
        return l;
    }

    public static FlexLayout rowReverse() {
        FlexLayout l = new FlexLayout();
        l.direction(FlexDirection.ROW_REVERSE);
        return l;
    }

    public static FlexLayout column() {
        FlexLayout l = new FlexLayout();
        l.direction(FlexDirection.COLUMN);
        return l;
    }

    public static FlexLayout columnReverse() {
        FlexLayout l = new FlexLayout();
        l.direction(FlexDirection.COLUMN_REVERSE);
        return l;
    }

    public static FlexLayout wrapRow() {
        FlexLayout l = new FlexLayout();
        l.direction(FlexDirection.ROW).wrap(FlexWrap.WRAP);
        return l;
    }

    public static FlexLayout wrapColumn() {
        FlexLayout l = new FlexLayout();
        l.direction(FlexDirection.COLUMN).wrap(FlexWrap.WRAP);
        return l;
    }

    public static FlexLayout from(String css) {
        ua.wildwinner.cyankitty.flex.FlexLayout base = ua.wildwinner.cyankitty.flex.FlexLayout.from(css);
        FlexLayout l = new FlexLayout();
        l.direction(base.direction)
                .wrap(base.wrap)
                .justifyContent(base.justifyContent)
                .alignItems(base.alignItems)
                .alignContent(base.alignContent)
                .gap(base.rowGap, base.columnGap)
                .padding(base.paddingTop, base.paddingRight, base.paddingBottom, base.paddingLeft)
                .ignoreInvisible(base.ignoreInvisible);
        return l;
    }
}
