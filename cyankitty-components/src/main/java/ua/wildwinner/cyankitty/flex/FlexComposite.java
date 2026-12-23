package ua.wildwinner.cyankitty.flex;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;

/**
 * A ready-to-use {@link Composite} pre-configured with {@link FlexLayout}.
 * <p>Allows configuring flex properties fluently directly on the composite instance:
 * <pre>{@code
 * FlexComposite card = new FlexComposite(parent, SWT.NONE)
 *     .row()
 *     .wrap()
 *     .gap(12)
 *     .alignItems(AlignItems.CENTER)
 *     .justifyContent(JustifyContent.SPACE_BETWEEN)
 *     .padding(16);
 *
 * card.add(new Label(card, SWT.NONE), FlexData.grow(1));
 * card.add(new Button(card, SWT.PUSH), FlexData.from("flex: 0 0 auto; margin-left: 8px;"));
 * }</pre>
 */
public class FlexComposite extends Composite {

    private final FlexLayout flexLayout;

    public FlexComposite(Composite parent, int style) {
        this(parent, style, new FlexLayout());
    }

    public FlexComposite(Composite parent, int style, FlexLayout layout) {
        super(parent, style);
        this.flexLayout = layout != null ? layout : new FlexLayout();
        super.setLayout(this.flexLayout);
    }

    public FlexLayout getFlexLayout() {
        return flexLayout;
    }

    public FlexComposite row() {
        flexLayout.direction(FlexDirection.ROW);
        return this;
    }

    public FlexComposite rowReverse() {
        flexLayout.direction(FlexDirection.ROW_REVERSE);
        return this;
    }

    public FlexComposite column() {
        flexLayout.direction(FlexDirection.COLUMN);
        return this;
    }

    public FlexComposite columnReverse() {
        flexLayout.direction(FlexDirection.COLUMN_REVERSE);
        return this;
    }

    public FlexComposite wrap() {
        flexLayout.wrap(FlexWrap.WRAP);
        return this;
    }

    public FlexComposite wrapReverse() {
        flexLayout.wrap(FlexWrap.WRAP_REVERSE);
        return this;
    }

    public FlexComposite noWrap() {
        flexLayout.wrap(FlexWrap.NOWRAP);
        return this;
    }

    public FlexComposite justifyContent(JustifyContent justifyContent) {
        flexLayout.justifyContent(justifyContent);
        return this;
    }

    public FlexComposite alignItems(AlignItems alignItems) {
        flexLayout.alignItems(alignItems);
        return this;
    }

    public FlexComposite alignContent(AlignContent alignContent) {
        flexLayout.alignContent(alignContent);
        return this;
    }

    public FlexComposite gap(int gap) {
        flexLayout.gap(gap);
        return this;
    }

    public FlexComposite gap(int rowGap, int columnGap) {
        flexLayout.gap(rowGap, columnGap);
        return this;
    }

    public FlexComposite rowGap(int rowGap) {
        flexLayout.rowGap(rowGap);
        return this;
    }

    public FlexComposite columnGap(int columnGap) {
        flexLayout.columnGap(columnGap);
        return this;
    }

    public FlexComposite padding(int all) {
        flexLayout.padding(all);
        return this;
    }

    public FlexComposite padding(int horizontal, int vertical) {
        flexLayout.padding(horizontal, vertical);
        return this;
    }

    public FlexComposite padding(int top, int right, int bottom, int left) {
        flexLayout.padding(top, right, bottom, left);
        return this;
    }

    public FlexComposite css(String flexCss) {
        FlexLayout parsed = FlexLayout.from(flexCss);
        flexLayout.direction(parsed.direction)
                .wrap(parsed.wrap)
                .justifyContent(parsed.justifyContent)
                .alignItems(parsed.alignItems)
                .alignContent(parsed.alignContent)
                .gap(parsed.rowGap, parsed.columnGap)
                .padding(parsed.paddingTop, parsed.paddingRight, parsed.paddingBottom, parsed.paddingLeft);
        return this;
    }

    /**
     * Attaches {@link FlexData} to the given child and returns it.
     */
    public <T extends Control> T add(T control, FlexData data) {
        control.setLayoutData(data);
        return control;
    }

    /**
     * Attaches CSS-parsed {@link FlexData} to the given child and returns it.
     */
    public <T extends Control> T add(T control, String flexDataCss) {
        control.setLayoutData(FlexData.from(flexDataCss));
        return control;
    }
}
