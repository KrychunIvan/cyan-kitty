package ua.wildwinner.cyankitty;

import ua.wildwinner.cyankitty.flex.AlignSelf;

/**
 * Top-level convenience alias for {@link ua.wildwinner.cyankitty.flex.FlexData}.
 */
public class FlexData extends ua.wildwinner.cyankitty.flex.FlexData {

    public FlexData() {
        super();
    }

    public FlexData(float grow) {
        super(grow);
    }

    public FlexData(float grow, float shrink) {
        super(grow, shrink);
    }

    public FlexData(float grow, float shrink, int basis) {
        super(grow, shrink, basis);
    }

    public static FlexData create() {
        return new FlexData();
    }

    public static FlexData of(float grow) {
        return new FlexData(grow);
    }

    public static FlexData of(float grow, float shrink) {
        return new FlexData(grow, shrink);
    }

    public static FlexData of(float grow, float shrink, int basis) {
        return new FlexData(grow, shrink, basis);
    }

    public static FlexData ofGrow(float grow) {
        return (FlexData) new FlexData().grow(grow);
    }

    public static FlexData ofShrink(float shrink) {
        return (FlexData) new FlexData().shrink(shrink);
    }

    public static FlexData ofBasis(int basis) {
        return (FlexData) new FlexData().basis(basis);
    }

    public static FlexData ofBasisPercent(float percent) {
        return (FlexData) new FlexData().basisPercent(percent);
    }

    public static FlexData ofAlign(AlignSelf alignSelf) {
        return (FlexData) new FlexData().alignSelf(alignSelf);
    }

    public static FlexData ofFixed(int width, int height) {
        return (FlexData) new FlexData().fixedSize(width, height);
    }

    public static FlexData from(String css) {
        ua.wildwinner.cyankitty.flex.FlexData base = ua.wildwinner.cyankitty.flex.FlexData.from(css);
        FlexData data = new FlexData();
        data.grow = base.grow;
        data.shrink = base.shrink;
        data.basis = base.basis;
        data.basisPercent = base.basisPercent;
        data.alignSelf = base.alignSelf;
        data.order = base.order;
        data.minWidth = base.minWidth;
        data.maxWidth = base.maxWidth;
        data.minHeight = base.minHeight;
        data.maxHeight = base.maxHeight;
        data.widthHint = base.widthHint;
        data.heightHint = base.heightHint;
        data.marginTop = base.marginTop;
        data.marginRight = base.marginRight;
        data.marginBottom = base.marginBottom;
        data.marginLeft = base.marginLeft;
        data.exclude = base.exclude;
        return data;
    }
}
