package ua.wildwinner.cyankitty.css;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.layout.*;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Layout;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;
import org.w3c.dom.css.CSSValueList;

/** The space of the standard layouts: padding and gap of a composite, width and height of a control in a grid. */
public class LayoutCSSHandler extends AbstractCSSPropertySWTHandler {

    @Override
    protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine) {
        if (pseudo != null) {
            return;
        }
        Layout layout = control instanceof Composite ? ((Composite) control).getLayout() : null;
        switch (property) {
            case "width":
                if (control.getLayoutData() instanceof GridData) {
                    ((GridData) control.getLayoutData()).widthHint = pixels(value);
                }
                break;
            case "height":
                if (control.getLayoutData() instanceof GridData) {
                    ((GridData) control.getLayoutData()).heightHint = pixels(value);
                }
                break;
            case "padding":
                setPadding(layout, value);
                break;
            case "gap":
                setGap(layout, pixels(value));
                break;
        }
    }

    /** In the order of CSS: all; vertical, horizontal; top, right, bottom, left. */
    private void setPadding(Layout layout, CSSValue value) {
        CSSValueList list = value instanceof CSSValueList ? (CSSValueList) value : null;
        int top = pixels(list == null ? value : list.item(0));
        int right = list == null ? top : pixels(list.item(1));
        int bottom = list == null || list.getLength() < 3 ? top : pixels(list.item(2));
        int left = list == null || list.getLength() < 4 ? right : pixels(list.item(3));

        if (layout instanceof GridLayout) {
            GridLayout grid = (GridLayout) layout;
            grid.marginWidth = grid.marginHeight = 0;
            grid.marginTop = top;
            grid.marginRight = right;
            grid.marginBottom = bottom;
            grid.marginLeft = left;
        } else if (layout instanceof FormLayout) {
            FormLayout form = (FormLayout) layout;
            form.marginWidth = form.marginHeight = 0;
            form.marginTop = top;
            form.marginRight = right;
            form.marginBottom = bottom;
            form.marginLeft = left;
        } else if (layout instanceof RowLayout) {
            RowLayout row = (RowLayout) layout;
            row.marginWidth = row.marginHeight = 0;
            row.marginTop = top;
            row.marginRight = right;
            row.marginBottom = bottom;
            row.marginLeft = left;
        } else if (layout instanceof FillLayout) {
            ((FillLayout) layout).marginWidth = left;
            ((FillLayout) layout).marginHeight = top;
        }
    }

    private void setGap(Layout layout, int gap) {
        if (layout instanceof GridLayout) {
            ((GridLayout) layout).horizontalSpacing = gap;
            ((GridLayout) layout).verticalSpacing = gap;
        } else if (layout instanceof FormLayout) {
            ((FormLayout) layout).spacing = gap;
        } else if (layout instanceof RowLayout) {
            ((RowLayout) layout).spacing = gap;
        } else if (layout instanceof FillLayout) {
            ((FillLayout) layout).spacing = gap;
        }
    }

    private int pixels(CSSValue value) {
        CSSPrimitiveValue primitive = (CSSPrimitiveValue) value;

        return Math.round(primitive.getFloatValue(primitive.getPrimitiveType()));
    }

    @Override
    protected String retrieveCSSProperty(Control control, String property, String pseudo, CSSEngine engine) {
        return null;
    }
}
