package ua.wildwinner.cyankitty.flex;

import org.eclipse.swt.SWT;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Layout data for controls placed in a {@link FlexLayout}.
 * Models CSS Flexbox item properties such as {@code flex-grow}, {@code flex-shrink},
 * {@code flex-basis}, {@code align-self}, {@code order}, margins, and min/max sizing constraints.
 */
public class FlexData {

    public float grow = 0.0f;
    public float shrink = 1.0f;
    public int basis = SWT.DEFAULT;
    public float basisPercent = -1.0f;
    public AlignSelf alignSelf = AlignSelf.AUTO;
    public int order = 0;

    public int minWidth = SWT.DEFAULT;
    public int maxWidth = SWT.DEFAULT;
    public int minHeight = SWT.DEFAULT;
    public int maxHeight = SWT.DEFAULT;

    public int widthHint = SWT.DEFAULT;
    public int heightHint = SWT.DEFAULT;

    public int marginTop = 0;
    public int marginRight = 0;
    public int marginBottom = 0;
    public int marginLeft = 0;

    public boolean exclude = false;

    public FlexData() {
    }

    public FlexData(float grow) {
        this.grow = grow;
    }

    public FlexData(float grow, float shrink) {
        this.grow = grow;
        this.shrink = shrink;
    }

    public FlexData(float grow, float shrink, int basis) {
        this.grow = grow;
        this.shrink = shrink;
        this.basis = basis;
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
        return new FlexData().grow(grow);
    }

    public static FlexData ofShrink(float shrink) {
        return new FlexData().shrink(shrink);
    }

    public static FlexData ofBasis(int basis) {
        return new FlexData().basis(basis);
    }

    public static FlexData ofBasisPercent(float percent) {
        return new FlexData().basisPercent(percent);
    }

    public static FlexData ofAlign(AlignSelf alignSelf) {
        return new FlexData().alignSelf(alignSelf);
    }

    public static FlexData ofFixed(int width, int height) {
        return new FlexData().fixedSize(width, height);
    }

    public FlexData grow(float grow) {
        this.grow = grow;
        return this;
    }

    public FlexData shrink(float shrink) {
        this.shrink = shrink;
        return this;
    }

    public FlexData basis(int basis) {
        this.basis = basis;
        this.basisPercent = -1.0f;
        return this;
    }

    public FlexData basisPercent(float percent) {
        this.basisPercent = percent;
        this.basis = SWT.DEFAULT;
        return this;
    }

    public FlexData flex(float grow, float shrink, int basis) {
        this.grow = grow;
        this.shrink = shrink;
        this.basis = basis;
        this.basisPercent = -1.0f;
        return this;
    }

    public FlexData flex(float grow, float shrink) {
        this.grow = grow;
        this.shrink = shrink;
        return this;
    }

    public FlexData alignSelf(AlignSelf alignSelf) {
        this.alignSelf = alignSelf != null ? alignSelf : AlignSelf.AUTO;
        return this;
    }

    public FlexData order(int order) {
        this.order = order;
        return this;
    }

    public FlexData minWidth(int minWidth) {
        this.minWidth = minWidth;
        return this;
    }

    public FlexData maxWidth(int maxWidth) {
        this.maxWidth = maxWidth;
        return this;
    }

    public FlexData minHeight(int minHeight) {
        this.minHeight = minHeight;
        return this;
    }

    public FlexData maxHeight(int maxHeight) {
        this.maxHeight = maxHeight;
        return this;
    }

    public FlexData minSize(int width, int height) {
        this.minWidth = width;
        this.minHeight = height;
        return this;
    }

    public FlexData maxSize(int width, int height) {
        this.maxWidth = width;
        this.maxHeight = height;
        return this;
    }

    public FlexData fixedSize(int width, int height) {
        this.widthHint = width;
        this.heightHint = height;
        this.basis = width;
        this.minWidth = width;
        this.maxWidth = width;
        this.minHeight = height;
        this.maxHeight = height;
        this.grow = 0.0f;
        this.shrink = 0.0f;
        return this;
    }

    public FlexData width(int width) {
        this.widthHint = width;
        this.basis = width;
        return this;
    }

    public FlexData height(int height) {
        this.heightHint = height;
        return this;
    }

    public FlexData margin(int all) {
        this.marginTop = all;
        this.marginRight = all;
        this.marginBottom = all;
        this.marginLeft = all;
        return this;
    }

    public FlexData margin(int horizontal, int vertical) {
        this.marginLeft = horizontal;
        this.marginRight = horizontal;
        this.marginTop = vertical;
        this.marginBottom = vertical;
        return this;
    }

    public FlexData margin(int top, int right, int bottom, int left) {
        this.marginTop = top;
        this.marginRight = right;
        this.marginBottom = bottom;
        this.marginLeft = left;
        return this;
    }

    public FlexData marginTop(int top) {
        this.marginTop = top;
        return this;
    }

    public FlexData marginRight(int right) {
        this.marginRight = right;
        return this;
    }

    public FlexData marginBottom(int bottom) {
        this.marginBottom = bottom;
        return this;
    }

    public FlexData marginLeft(int left) {
        this.marginLeft = left;
        return this;
    }

    public FlexData exclude(boolean exclude) {
        this.exclude = exclude;
        return this;
    }

    public boolean isExcluded() {
        return exclude;
    }

    // --- CSS String Parser ---

    private static final Pattern DECLARATION_PATTERN = Pattern.compile("([a-zA-Z\\-]+)\\s*:\\s*([^;]+)");

    /**
     * Parses CSS declarations into a {@link FlexData} instance.
     * <p>Supported properties:
     * <ul>
     *   <li>{@code flex: 1} | {@code flex: 1 1 auto} | {@code flex: 0 0 100px} | {@code flex: none} | {@code flex: auto}</li>
     *   <li>{@code flex-grow: <number>}</li>
     *   <li>{@code flex-shrink: <number>}</li>
     *   <li>{@code flex-basis: <length> | <percentage> | auto}</li>
     *   <li>{@code align-self: auto | flex-start | flex-end | center | baseline | stretch}</li>
     *   <li>{@code order: <integer>}</li>
     *   <li>{@code margin: <1 to 4 values>} | {@code margin-top}, {@code margin-right}, etc.</li>
     *   <li>{@code min-width}, {@code max-width}, {@code min-height}, {@code max-height}</li>
     *   <li>{@code width}, {@code height}</li>
     * </ul>
     */
    public static FlexData from(String css) {
        FlexData data = new FlexData();
        if (css == null || css.trim().isEmpty()) {
            return data;
        }

        Matcher matcher = DECLARATION_PATTERN.matcher(css);
        while (matcher.find()) {
            String property = matcher.group(1).trim().toLowerCase();
            String value = matcher.group(2).trim();
            data.applyProperty(property, value);
        }

        return data;
    }

    private void applyProperty(String property, String value) {
        switch (property) {
            case "flex":
                parseFlexShorthand(value);
                break;
            case "flex-grow":
                try {
                    this.grow = Float.parseFloat(value);
                } catch (NumberFormatException ignored) {}
                break;
            case "flex-shrink":
                try {
                    this.shrink = Float.parseFloat(value);
                } catch (NumberFormatException ignored) {}
                break;
            case "flex-basis":
                parseFlexBasis(value);
                break;
            case "align-self":
                this.alignSelf = AlignSelf.fromString(value);
                break;
            case "order":
                try {
                    this.order = Integer.parseInt(value);
                } catch (NumberFormatException ignored) {}
                break;
            case "margin":
                parseMargins(value);
                break;
            case "margin-top":
                this.marginTop = parsePixel(value, 0);
                break;
            case "margin-right":
                this.marginRight = parsePixel(value, 0);
                break;
            case "margin-bottom":
                this.marginBottom = parsePixel(value, 0);
                break;
            case "margin-left":
                this.marginLeft = parsePixel(value, 0);
                break;
            case "min-width":
                this.minWidth = parsePixel(value, SWT.DEFAULT);
                break;
            case "max-width":
                this.maxWidth = parsePixel(value, SWT.DEFAULT);
                break;
            case "min-height":
                this.minHeight = parsePixel(value, SWT.DEFAULT);
                break;
            case "max-height":
                this.maxHeight = parsePixel(value, SWT.DEFAULT);
                break;
            case "width":
                this.widthHint = parsePixel(value, SWT.DEFAULT);
                if (this.basis == SWT.DEFAULT) {
                    this.basis = this.widthHint;
                }
                break;
            case "height":
                this.heightHint = parsePixel(value, SWT.DEFAULT);
                break;
        }
    }

    private void parseFlexShorthand(String value) {
        String val = value.trim().toLowerCase();
        if ("none".equals(val)) {
            this.grow = 0.0f;
            this.shrink = 0.0f;
            this.basis = SWT.DEFAULT;
            this.basisPercent = -1.0f;
            return;
        }
        if ("auto".equals(val)) {
            this.grow = 1.0f;
            this.shrink = 1.0f;
            this.basis = SWT.DEFAULT;
            this.basisPercent = -1.0f;
            return;
        }
        if ("initial".equals(val)) {
            this.grow = 0.0f;
            this.shrink = 1.0f;
            this.basis = SWT.DEFAULT;
            this.basisPercent = -1.0f;
            return;
        }

        String[] parts = val.split("\\s+");
        if (parts.length == 1) {
            if (isNumber(parts[0])) {
                this.grow = Float.parseFloat(parts[0]);
                this.shrink = 1.0f;
                this.basis = 0;
                this.basisPercent = -1.0f;
            } else {
                parseFlexBasis(parts[0]);
            }
        } else if (parts.length == 2) {
            try {
                this.grow = Float.parseFloat(parts[0]);
            } catch (NumberFormatException ignored) {}

            if (isNumber(parts[1])) {
                try {
                    this.shrink = Float.parseFloat(parts[1]);
                    this.basis = 0;
                    this.basisPercent = -1.0f;
                } catch (NumberFormatException ignored) {}
            } else {
                this.shrink = 1.0f;
                parseFlexBasis(parts[1]);
            }
        } else if (parts.length >= 3) {
            try {
                this.grow = Float.parseFloat(parts[0]);
                this.shrink = Float.parseFloat(parts[1]);
            } catch (NumberFormatException ignored) {}
            parseFlexBasis(parts[2]);
        }
    }

    private void parseFlexBasis(String value) {
        String s = value.trim().toLowerCase();
        if ("auto".equals(s)) {
            this.basis = SWT.DEFAULT;
            this.basisPercent = -1.0f;
        } else if (s.endsWith("%")) {
            try {
                this.basisPercent = Float.parseFloat(s.substring(0, s.length() - 1).trim());
                this.basis = SWT.DEFAULT;
            } catch (NumberFormatException ignored) {}
        } else {
            this.basis = parsePixel(s, SWT.DEFAULT);
            this.basisPercent = -1.0f;
        }
    }

    private void parseMargins(String value) {
        String[] parts = value.trim().split("\\s+");
        if (parts.length == 1) {
            int all = parsePixel(parts[0], 0);
            margin(all);
        } else if (parts.length == 2) {
            int vert = parsePixel(parts[0], 0);
            int horiz = parsePixel(parts[1], 0);
            margin(horiz, vert);
        } else if (parts.length == 3) {
            int top = parsePixel(parts[0], 0);
            int horiz = parsePixel(parts[1], 0);
            int bottom = parsePixel(parts[2], 0);
            margin(top, horiz, bottom, horiz);
        } else if (parts.length >= 4) {
            int top = parsePixel(parts[0], 0);
            int right = parsePixel(parts[1], 0);
            int bottom = parsePixel(parts[2], 0);
            int left = parsePixel(parts[3], 0);
            margin(top, right, bottom, left);
        }
    }

    private static boolean isNumber(String s) {
        try {
            Float.parseFloat(s);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static int parsePixel(String s, int defaultValue) {
        if (s == null) return defaultValue;
        String trimmed = s.trim().toLowerCase();
        if (trimmed.endsWith("px") || trimmed.endsWith("pt")) {
            trimmed = trimmed.substring(0, trimmed.length() - 2).trim();
        }
        try {
            return Math.round(Float.parseFloat(trimmed));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
