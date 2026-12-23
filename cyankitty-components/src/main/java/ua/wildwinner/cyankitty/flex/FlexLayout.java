package ua.wildwinner.cyankitty.flex;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Layout;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A full-featured CSS Flexbox layout manager for Eclipse SWT.
 * <p>Supports:
 * <ul>
 *   <li>{@link FlexDirection} (row, row-reverse, column, column-reverse)</li>
 *   <li>{@link FlexWrap} (nowrap, wrap, wrap-reverse)</li>
 *   <li>{@link JustifyContent} (flex-start, flex-end, center, space-between, space-around, space-evenly)</li>
 *   <li>{@link AlignItems} (stretch, flex-start, flex-end, center, baseline)</li>
 *   <li>{@link AlignSelf} (auto, stretch, flex-start, flex-end, center, baseline) per child</li>
 *   <li>{@link AlignContent} (stretch, flex-start, flex-end, center, space-between, space-around, space-evenly)</li>
 *   <li>Flex grow, flex shrink, and flex basis (pixels or percentage)</li>
 *   <li>Visual reordering via {@link FlexData#order}</li>
 *   <li>Gaps (uniform {@code gap}, {@code rowGap}, {@code columnGap})</li>
 *   <li>Container padding and per-item margins</li>
 *   <li>CSS declaration parsing for layout and child items</li>
 * </ul>
 */
public class FlexLayout extends Layout {

    private static final FlexData DEFAULT_DATA = new FlexData();

    public FlexDirection direction = FlexDirection.ROW;
    public FlexWrap wrap = FlexWrap.NOWRAP;
    public JustifyContent justifyContent = JustifyContent.FLEX_START;
    public AlignItems alignItems = AlignItems.STRETCH;
    public AlignContent alignContent = AlignContent.STRETCH;

    public int rowGap = 0;
    public int columnGap = 0;

    public int paddingTop = 0;
    public int paddingRight = 0;
    public int paddingBottom = 0;
    public int paddingLeft = 0;

    public boolean ignoreInvisible = true;

    public FlexLayout() {
    }

    public static FlexLayout row() {
        return new FlexLayout().direction(FlexDirection.ROW);
    }

    public static FlexLayout rowReverse() {
        return new FlexLayout().direction(FlexDirection.ROW_REVERSE);
    }

    public static FlexLayout column() {
        return new FlexLayout().direction(FlexDirection.COLUMN);
    }

    public static FlexLayout columnReverse() {
        return new FlexLayout().direction(FlexDirection.COLUMN_REVERSE);
    }

    public static FlexLayout wrapRow() {
        return new FlexLayout().direction(FlexDirection.ROW).wrap(FlexWrap.WRAP);
    }

    public static FlexLayout wrapColumn() {
        return new FlexLayout().direction(FlexDirection.COLUMN).wrap(FlexWrap.WRAP);
    }

    // --- Fluent Setters ---

    public FlexLayout direction(FlexDirection direction) {
        this.direction = direction != null ? direction : FlexDirection.ROW;
        return this;
    }

    public FlexLayout wrap(FlexWrap wrap) {
        this.wrap = wrap != null ? wrap : FlexWrap.NOWRAP;
        return this;
    }

    public FlexLayout wrap() {
        return wrap(FlexWrap.WRAP);
    }

    public FlexLayout noWrap() {
        return wrap(FlexWrap.NOWRAP);
    }

    public FlexLayout justifyContent(JustifyContent justifyContent) {
        this.justifyContent = justifyContent != null ? justifyContent : JustifyContent.FLEX_START;
        return this;
    }

    public FlexLayout alignItems(AlignItems alignItems) {
        this.alignItems = alignItems != null ? alignItems : AlignItems.STRETCH;
        return this;
    }

    public FlexLayout alignContent(AlignContent alignContent) {
        this.alignContent = alignContent != null ? alignContent : AlignContent.STRETCH;
        return this;
    }

    public FlexLayout gap(int gap) {
        this.rowGap = gap;
        this.columnGap = gap;
        return this;
    }

    public FlexLayout gap(int rowGap, int columnGap) {
        this.rowGap = rowGap;
        this.columnGap = columnGap;
        return this;
    }

    public FlexLayout rowGap(int rowGap) {
        this.rowGap = rowGap;
        return this;
    }

    public FlexLayout columnGap(int columnGap) {
        this.columnGap = columnGap;
        return this;
    }

    public FlexLayout padding(int all) {
        this.paddingTop = all;
        this.paddingRight = all;
        this.paddingBottom = all;
        this.paddingLeft = all;
        return this;
    }

    public FlexLayout padding(int horizontal, int vertical) {
        this.paddingLeft = horizontal;
        this.paddingRight = horizontal;
        this.paddingTop = vertical;
        this.paddingBottom = vertical;
        return this;
    }

    public FlexLayout padding(int top, int right, int bottom, int left) {
        this.paddingTop = top;
        this.paddingRight = right;
        this.paddingBottom = bottom;
        this.paddingLeft = left;
        return this;
    }

    public FlexLayout paddingTop(int paddingTop) {
        this.paddingTop = paddingTop;
        return this;
    }

    public FlexLayout paddingRight(int paddingRight) {
        this.paddingRight = paddingRight;
        return this;
    }

    public FlexLayout paddingBottom(int paddingBottom) {
        this.paddingBottom = paddingBottom;
        return this;
    }

    public FlexLayout paddingLeft(int paddingLeft) {
        this.paddingLeft = paddingLeft;
        return this;
    }

    public FlexLayout ignoreInvisible(boolean ignoreInvisible) {
        this.ignoreInvisible = ignoreInvisible;
        return this;
    }

    // --- Layout Algorithm Implementation ---

    @Override
    protected Point computeSize(Composite composite, int wHint, int hHint, boolean flushCache) {
        boolean isRow = direction.isRow();

        int padHoriz = paddingLeft + paddingRight;
        int padVert = paddingTop + paddingBottom;

        int availableMain = isRow
                ? (wHint != SWT.DEFAULT ? Math.max(0, wHint - padHoriz) : -1)
                : (hHint != SWT.DEFAULT ? Math.max(0, hHint - padVert) : -1);

        int availableCross = isRow
                ? (hHint != SWT.DEFAULT ? Math.max(0, hHint - padVert) : -1)
                : (wHint != SWT.DEFAULT ? Math.max(0, wHint - padHoriz) : -1);

        FlexPlan plan = calculatePlan(composite, availableMain, availableCross, flushCache);

        if (plan.items.isEmpty()) {
            int w = wHint != SWT.DEFAULT ? wHint : padHoriz;
            int h = hHint != SWT.DEFAULT ? hHint : padVert;
            return new Point(w, h);
        }

        int mainGap = isRow ? columnGap : rowGap;
        int crossGap = isRow ? rowGap : columnGap;

        int computedMain = 0;
        for (FlexLine line : plan.lines) {
            computedMain = Math.max(computedMain, line.mainSize);
        }

        int computedCross = 0;
        for (int i = 0; i < plan.lines.size(); i++) {
            computedCross += plan.lines.get(i).crossSize;
            if (i > 0) computedCross += crossGap;
        }

        int width;
        int height;
        if (isRow) {
            width = (wHint != SWT.DEFAULT) ? wHint : (computedMain + padHoriz);
            height = (hHint != SWT.DEFAULT) ? hHint : (computedCross + padVert);
        } else {
            width = (wHint != SWT.DEFAULT) ? wHint : (computedCross + padHoriz);
            height = (hHint != SWT.DEFAULT) ? hHint : (computedMain + padVert);
        }

        return new Point(Math.max(0, width), Math.max(0, height));
    }

    @Override
    protected void layout(Composite composite, boolean flushCache) {
        Rectangle clientArea = composite.getClientArea();
        if (clientArea.width <= 0 && clientArea.height <= 0) {
            return;
        }

        boolean isRow = direction.isRow();
        boolean isRowReverse = direction == FlexDirection.ROW_REVERSE;
        boolean isColReverse = direction == FlexDirection.COLUMN_REVERSE;
        boolean isWrapReverse = wrap.isReverse();

        int padMainStart = isRow ? (isRowReverse ? paddingRight : paddingLeft) : (isColReverse ? paddingBottom : paddingTop);
        int padMainEnd = isRow ? (isRowReverse ? paddingLeft : paddingRight) : (isColReverse ? paddingTop : paddingBottom);
        int padCrossStart = isRow ? (isWrapReverse ? paddingBottom : paddingTop) : (isWrapReverse ? paddingRight : paddingLeft);
        int padCrossEnd = isRow ? (isWrapReverse ? paddingTop : paddingBottom) : (isWrapReverse ? paddingLeft : paddingRight);

        int clientMain = isRow ? clientArea.width : clientArea.height;
        int clientCross = isRow ? clientArea.height : clientArea.width;

        int availableMain = Math.max(0, clientMain - padMainStart - padMainEnd);
        int availableCross = Math.max(0, clientCross - padCrossStart - padCrossEnd);

        FlexPlan plan = calculatePlan(composite, availableMain, availableCross, flushCache);
        if (plan.items.isEmpty()) {
            return;
        }

        int mainGap = isRow ? columnGap : rowGap;
        int crossGap = isRow ? rowGap : columnGap;

        // 1. Distribute cross space across lines (align-content)
        int totalLinesCross = 0;
        for (int i = 0; i < plan.lines.size(); i++) {
            totalLinesCross += plan.lines.get(i).crossSize;
            if (i > 0) totalLinesCross += crossGap;
        }
        int freeCross = availableCross - totalLinesCross;

        int lineStartCrossOffset = padCrossStart;
        int lineCrossGap = crossGap;

        if (freeCross > 0) {
            if (alignContent == AlignContent.STRETCH) {
                int extraPerLine = freeCross / plan.lines.size();
                int rem = freeCross % plan.lines.size();
                for (int i = 0; i < plan.lines.size(); i++) {
                    plan.lines.get(i).crossSize += extraPerLine + (i < rem ? 1 : 0);
                }
            } else if (alignContent == AlignContent.FLEX_END) {
                lineStartCrossOffset += freeCross;
            } else if (alignContent == AlignContent.CENTER) {
                lineStartCrossOffset += freeCross / 2;
            } else if (plan.lines.size() > 1) {
                if (alignContent == AlignContent.SPACE_BETWEEN) {
                    lineCrossGap += freeCross / (plan.lines.size() - 1);
                } else if (alignContent == AlignContent.SPACE_AROUND) {
                    int space = freeCross / plan.lines.size();
                    lineStartCrossOffset += space / 2;
                    lineCrossGap += space;
                } else if (alignContent == AlignContent.SPACE_EVENLY) {
                    int space = freeCross / (plan.lines.size() + 1);
                    lineStartCrossOffset += space;
                    lineCrossGap += space;
                }
            } else if (alignContent == AlignContent.SPACE_AROUND || alignContent == AlignContent.SPACE_EVENLY) {
                lineStartCrossOffset += freeCross / 2;
            }
        }

        // 2. Position lines and items
        int currentLineCross = lineStartCrossOffset;
        for (int lineIdx = 0; lineIdx < plan.lines.size(); lineIdx++) {
            FlexLine line = plan.lines.get(lineIdx);

            int lineFreeMain = Math.max(0, availableMain - line.mainSize);
            int itemMainStart = padMainStart;
            int itemMainGap = mainGap;

            if (lineFreeMain > 0 && !line.items.isEmpty()) {
                switch (justifyContent) {
                    case FLEX_START:
                        break;
                    case FLEX_END:
                        itemMainStart += lineFreeMain;
                        break;
                    case CENTER:
                        itemMainStart += lineFreeMain / 2;
                        break;
                    case SPACE_BETWEEN:
                        if (line.items.size() > 1) {
                            itemMainGap += lineFreeMain / (line.items.size() - 1);
                        }
                        break;
                    case SPACE_AROUND: {
                        int space = lineFreeMain / line.items.size();
                        itemMainStart += space / 2;
                        itemMainGap += space;
                        break;
                    }
                    case SPACE_EVENLY: {
                        int space = lineFreeMain / (line.items.size() + 1);
                        itemMainStart += space;
                        itemMainGap += space;
                        break;
                    }
                }
            }

            int currentItemMain = itemMainStart;
            for (int itemIdx = 0; itemIdx < line.items.size(); itemIdx++) {
                FlexItem item = line.items.get(itemIdx);

                // Main position
                int itemMainPos = currentItemMain + item.mainMarginStart;
                currentItemMain += item.mainMarginStart + item.targetMain + item.mainMarginEnd + itemMainGap;

                // Cross position & size within line
                AlignSelf selfAlign = item.data.alignSelf != AlignSelf.AUTO
                        ? item.data.alignSelf
                        : AlignSelf.fromAlignItems(alignItems);
                AlignItems resolvedAlign = selfAlign.resolve(alignItems);

                int lineAvailableCrossForItem = Math.max(0, line.crossSize - item.crossMarginStart - item.crossMarginEnd);
                int finalItemCross;
                int itemCrossPos;

                if (resolvedAlign == AlignItems.STRETCH) {
                    finalItemCross = lineAvailableCrossForItem;
                    if (isRow && item.data.maxHeight != SWT.DEFAULT) {
                        finalItemCross = Math.min(finalItemCross, item.data.maxHeight);
                    } else if (!isRow && item.data.maxWidth != SWT.DEFAULT) {
                        finalItemCross = Math.min(finalItemCross, item.data.maxWidth);
                    }
                    itemCrossPos = currentLineCross + item.crossMarginStart;
                } else if (resolvedAlign == AlignItems.FLEX_END) {
                    finalItemCross = item.targetCross;
                    itemCrossPos = currentLineCross + line.crossSize - item.crossMarginEnd - finalItemCross;
                } else if (resolvedAlign == AlignItems.CENTER) {
                    finalItemCross = item.targetCross;
                    itemCrossPos = currentLineCross + item.crossMarginStart + (lineAvailableCrossForItem - finalItemCross) / 2;
                } else { // FLEX_START or BASELINE
                    finalItemCross = item.targetCross;
                    itemCrossPos = currentLineCross + item.crossMarginStart;
                }

                // Map main/cross coordinates to SWT (x, y, w, h)
                int x;
                int y;
                int w;
                int h;

                if (isRow) {
                    w = item.targetMain;
                    h = finalItemCross;
                    x = isRowReverse ? (clientMain - (itemMainPos + w)) : itemMainPos;
                    y = isWrapReverse ? (clientCross - (itemCrossPos + h)) : itemCrossPos;
                } else {
                    w = finalItemCross;
                    h = item.targetMain;
                    y = isColReverse ? (clientMain - (itemMainPos + h)) : itemMainPos;
                    x = isWrapReverse ? (clientCross - (itemCrossPos + w)) : itemCrossPos;
                }

                item.control.setBounds(clientArea.x + x, clientArea.y + y, Math.max(0, w), Math.max(0, h));
            }

            currentLineCross += line.crossSize + lineCrossGap;
        }
    }

    // --- Flex Calculations Engine ---

    private FlexPlan calculatePlan(Composite composite, int availableMain, int availableCross, boolean flushCache) {
        boolean isRow = direction.isRow();
        boolean isRowReverse = direction == FlexDirection.ROW_REVERSE;
        boolean isColReverse = direction == FlexDirection.COLUMN_REVERSE;
        boolean isWrapReverse = wrap.isReverse();

        int mainGap = isRow ? columnGap : rowGap;

        // 1. Collect and filter visible children
        Control[] children = composite.getChildren();
        List<FlexItem> items = new ArrayList<>();

        for (Control child : children) {
            if (child.isDisposed()) continue;
            if (ignoreInvisible && !child.getVisible()) continue;

            Object ld = child.getLayoutData();
            FlexData data = (ld instanceof FlexData) ? (FlexData) ld : DEFAULT_DATA;
            if (data.isExcluded()) continue;

            FlexItem item = new FlexItem(child, data);

            // Assign margins relative to main and cross axes
            if (isRow) {
                item.mainMarginStart = isRowReverse ? data.marginRight : data.marginLeft;
                item.mainMarginEnd = isRowReverse ? data.marginLeft : data.marginRight;
                item.crossMarginStart = isWrapReverse ? data.marginBottom : data.marginTop;
                item.crossMarginEnd = isWrapReverse ? data.marginTop : data.marginBottom;
            } else {
                item.mainMarginStart = isColReverse ? data.marginBottom : data.marginTop;
                item.mainMarginEnd = isColReverse ? data.marginTop : data.marginBottom;
                item.crossMarginStart = isWrapReverse ? data.marginRight : data.marginLeft;
                item.crossMarginEnd = isWrapReverse ? data.marginLeft : data.marginRight;
            }

            items.add(item);
        }

        // Stable sort by order
        items.sort((a, b) -> Integer.compare(a.data.order, b.data.order));

        if (items.isEmpty()) {
            return new FlexPlan(items, new ArrayList<>());
        }

        // 2. Measure hypothetical sizes
        for (FlexItem item : items) {
            measureHypotheticalSize(item, isRow, availableMain, flushCache);
        }

        // 3. Line breaking
        List<FlexLine> lines = new ArrayList<>();
        if (!wrap.isWrap() || availableMain <= 0) {
            FlexLine line = new FlexLine();
            for (FlexItem item : items) {
                int itemOuterMain = item.targetMain + item.mainMarginStart + item.mainMarginEnd;
                line.addItem(item, itemOuterMain, mainGap);
            }
            lines.add(line);
        } else {
            FlexLine line = new FlexLine();
            for (FlexItem item : items) {
                int itemOuterMain = item.targetMain + item.mainMarginStart + item.mainMarginEnd;
                if (!line.items.isEmpty()) {
                    int needed = line.mainSize + mainGap + itemOuterMain;
                    if (needed > availableMain) {
                        lines.add(line);
                        line = new FlexLine();
                    }
                }
                line.addItem(item, itemOuterMain, mainGap);
            }
            if (!line.items.isEmpty()) {
                lines.add(line);
            }
        }

        // 4. Resolve grow and shrink per flex line
        for (FlexLine line : lines) {
            resolveLineLengths(line, isRow, availableMain, mainGap, flushCache);
        }

        return new FlexPlan(items, lines);
    }

    private void measureHypotheticalSize(FlexItem item, boolean isRow, int availableMain, boolean flushCache) {
        FlexData d = item.data;

        // Base main size
        int baseMain;
        if (d.basisPercent >= 0 && availableMain > 0) {
            baseMain = Math.round(availableMain * (d.basisPercent / 100.0f));
        } else if (d.basis != SWT.DEFAULT) {
            baseMain = d.basis;
        } else if (isRow && d.widthHint != SWT.DEFAULT) {
            baseMain = d.widthHint;
        } else if (!isRow && d.heightHint != SWT.DEFAULT) {
            baseMain = d.heightHint;
        } else {
            int wHint = isRow ? SWT.DEFAULT : (d.widthHint != SWT.DEFAULT ? d.widthHint : SWT.DEFAULT);
            int hHint = !isRow ? SWT.DEFAULT : (d.heightHint != SWT.DEFAULT ? d.heightHint : SWT.DEFAULT);
            Point sz = item.control.computeSize(wHint, hHint, flushCache);
            baseMain = isRow ? sz.x : sz.y;
        }

        // Clamp main size
        if (isRow) {
            if (d.minWidth != SWT.DEFAULT) baseMain = Math.max(baseMain, d.minWidth);
            if (d.maxWidth != SWT.DEFAULT) baseMain = Math.min(baseMain, d.maxWidth);
        } else {
            if (d.minHeight != SWT.DEFAULT) baseMain = Math.max(baseMain, d.minHeight);
            if (d.maxHeight != SWT.DEFAULT) baseMain = Math.min(baseMain, d.maxHeight);
        }
        baseMain = Math.max(0, baseMain);
        item.baseMain = baseMain;
        item.targetMain = baseMain;

        // Base cross size
        int baseCross;
        if (isRow && d.heightHint != SWT.DEFAULT) {
            baseCross = d.heightHint;
        } else if (!isRow && d.widthHint != SWT.DEFAULT) {
            baseCross = d.widthHint;
        } else {
            int wHint = isRow ? baseMain : SWT.DEFAULT;
            int hHint = !isRow ? baseMain : SWT.DEFAULT;
            Point sz = item.control.computeSize(wHint, hHint, flushCache);
            baseCross = isRow ? sz.y : sz.x;
        }

        // Clamp cross size
        if (isRow) {
            if (d.minHeight != SWT.DEFAULT) baseCross = Math.max(baseCross, d.minHeight);
            if (d.maxHeight != SWT.DEFAULT) baseCross = Math.min(baseCross, d.maxHeight);
        } else {
            if (d.minWidth != SWT.DEFAULT) baseCross = Math.max(baseCross, d.minWidth);
            if (d.maxWidth != SWT.DEFAULT) baseCross = Math.min(baseCross, d.maxWidth);
        }
        baseCross = Math.max(0, baseCross);
        item.baseCross = baseCross;
        item.targetCross = baseCross;
    }

    private void resolveLineLengths(FlexLine line, boolean isRow, int availableMain, int mainGap, boolean flushCache) {
        if (availableMain > 0) {
            int freeMain = availableMain - line.mainSize;

            if (freeMain > 0) {
                // Grow
                float totalGrow = 0.0f;
                for (FlexItem item : line.items) {
                    if (item.data.grow > 0) {
                        totalGrow += item.data.grow;
                    }
                }

                if (totalGrow > 0) {
                    int spaceToDistribute = totalGrow < 1.0f ? (int) (freeMain * totalGrow) : freeMain;
                    int distributed = 0;

                    for (FlexItem item : line.items) {
                        if (item.data.grow > 0) {
                            int delta = (int) Math.round((double) spaceToDistribute * item.data.grow / Math.max(totalGrow, 1.0f));
                            int maxMain = isRow ? item.data.maxWidth : item.data.maxHeight;
                            if (maxMain != SWT.DEFAULT && item.baseMain + delta > maxMain) {
                                delta = Math.max(0, maxMain - item.baseMain);
                            }
                            item.targetMain = item.baseMain + delta;
                            distributed += delta;
                        }
                    }

                    int remainder = spaceToDistribute - distributed;
                    for (FlexItem item : line.items) {
                        if (remainder == 0) break;
                        if (item.data.grow > 0) {
                            int maxMain = isRow ? item.data.maxWidth : item.data.maxHeight;
                            if (remainder > 0 && (maxMain == SWT.DEFAULT || item.targetMain < maxMain)) {
                                item.targetMain++;
                                remainder--;
                            } else if (remainder < 0 && item.targetMain > item.baseMain) {
                                item.targetMain--;
                                remainder++;
                            }
                        }
                    }
                }
            } else if (freeMain < 0) {
                // Shrink
                int absFree = Math.abs(freeMain);
                float totalScaledShrink = 0.0f;
                float totalShrink = 0.0f;

                for (FlexItem item : line.items) {
                    if (item.data.shrink > 0) {
                        totalShrink += item.data.shrink;
                        totalScaledShrink += item.data.shrink * item.baseMain;
                    }
                }

                if (totalScaledShrink > 0) {
                    int spaceToShrink = totalShrink < 1.0f ? (int) (absFree * totalShrink) : absFree;
                    int distributed = 0;

                    for (FlexItem item : line.items) {
                        if (item.data.shrink > 0) {
                            double scaled = (item.data.shrink * item.baseMain) / totalScaledShrink;
                            int delta = (int) Math.round(spaceToShrink * scaled);
                            int minMain = isRow ? item.data.minWidth : item.data.minHeight;
                            int floor = minMain != SWT.DEFAULT ? minMain : 0;
                            if (item.baseMain - delta < floor) {
                                delta = Math.max(0, item.baseMain - floor);
                            }
                            item.targetMain = item.baseMain - delta;
                            distributed += delta;
                        }
                    }

                    int remainder = spaceToShrink - distributed;
                    for (FlexItem item : line.items) {
                        if (remainder == 0) break;
                        if (item.data.shrink > 0) {
                            int minMain = isRow ? item.data.minWidth : item.data.minHeight;
                            int floor = minMain != SWT.DEFAULT ? minMain : 0;
                            if (remainder > 0 && item.targetMain > floor) {
                                item.targetMain--;
                                remainder--;
                            } else if (remainder < 0) {
                                item.targetMain++;
                                remainder++;
                            }
                        }
                    }
                }
            }
        }

        // Re-measure cross sizes and line total main size
        int maxCross = 0;
        int finalLineMain = 0;

        for (int i = 0; i < line.items.size(); i++) {
            FlexItem item = line.items.get(i);
            int wHint = isRow ? item.targetMain : SWT.DEFAULT;
            int hHint = !isRow ? item.targetMain : SWT.DEFAULT;

            if (isRow && item.data.heightHint != SWT.DEFAULT) {
                item.targetCross = item.data.heightHint;
            } else if (!isRow && item.data.widthHint != SWT.DEFAULT) {
                item.targetCross = item.data.widthHint;
            } else {
                Point sz = item.control.computeSize(wHint, hHint, flushCache);
                item.targetCross = isRow ? sz.y : sz.x;
            }

            if (isRow) {
                if (item.data.minHeight != SWT.DEFAULT) item.targetCross = Math.max(item.targetCross, item.data.minHeight);
                if (item.data.maxHeight != SWT.DEFAULT) item.targetCross = Math.min(item.targetCross, item.data.maxHeight);
            } else {
                if (item.data.minWidth != SWT.DEFAULT) item.targetCross = Math.max(item.targetCross, item.data.minWidth);
                if (item.data.maxWidth != SWT.DEFAULT) item.targetCross = Math.min(item.targetCross, item.data.maxWidth);
            }
            item.targetCross = Math.max(0, item.targetCross);

            maxCross = Math.max(maxCross, item.targetCross + item.crossMarginStart + item.crossMarginEnd);

            finalLineMain += item.targetMain + item.mainMarginStart + item.mainMarginEnd;
            if (i > 0) finalLineMain += mainGap;
        }

        line.crossSize = maxCross;
        line.mainSize = finalLineMain;
    }

    // --- CSS String Parser for FlexLayout ---

    private static final Pattern DECLARATION_PATTERN = Pattern.compile("([a-zA-Z\\-]+)\\s*:\\s*([^;]+)");

    /**
     * Parses CSS declarations into a {@link FlexLayout} instance.
     * <p>Supported properties:
     * <ul>
     *   <li>{@code flex-direction: row | row-reverse | column | column-reverse}</li>
     *   <li>{@code flex-wrap: nowrap | wrap | wrap-reverse}</li>
     *   <li>{@code flex-flow: <flex-direction> <flex-wrap>}</li>
     *   <li>{@code justify-content: flex-start | flex-end | center | space-between | space-around | space-evenly}</li>
     *   <li>{@code align-items: stretch | flex-start | flex-end | center | baseline}</li>
     *   <li>{@code align-content: stretch | flex-start | flex-end | center | space-between | space-around | space-evenly}</li>
     *   <li>{@code gap: <1 or 2 lengths>} | {@code row-gap}, {@code column-gap}</li>
     *   <li>{@code padding: <1 to 4 lengths>} | {@code padding-top}, {@code padding-right}, etc.</li>
     * </ul>
     */
    public static FlexLayout from(String css) {
        FlexLayout layout = new FlexLayout();
        if (css == null || css.trim().isEmpty()) {
            return layout;
        }

        Matcher matcher = DECLARATION_PATTERN.matcher(css);
        while (matcher.find()) {
            String property = matcher.group(1).trim().toLowerCase();
            String value = matcher.group(2).trim();
            layout.applyProperty(property, value);
        }

        return layout;
    }

    private void applyProperty(String property, String value) {
        switch (property) {
            case "flex-direction":
            case "direction":
                this.direction = FlexDirection.fromString(value);
                break;
            case "flex-wrap":
            case "wrap":
                this.wrap = FlexWrap.fromString(value);
                break;
            case "flex-flow":
                parseFlexFlow(value);
                break;
            case "justify-content":
                this.justifyContent = JustifyContent.fromString(value);
                break;
            case "align-items":
                this.alignItems = AlignItems.fromString(value);
                break;
            case "align-content":
                this.alignContent = AlignContent.fromString(value);
                break;
            case "gap":
                parseGap(value);
                break;
            case "row-gap":
                this.rowGap = FlexData.parsePixel(value, 0);
                break;
            case "column-gap":
                this.columnGap = FlexData.parsePixel(value, 0);
                break;
            case "padding":
                parsePadding(value);
                break;
            case "padding-top":
                this.paddingTop = FlexData.parsePixel(value, 0);
                break;
            case "padding-right":
                this.paddingRight = FlexData.parsePixel(value, 0);
                break;
            case "padding-bottom":
                this.paddingBottom = FlexData.parsePixel(value, 0);
                break;
            case "padding-left":
                this.paddingLeft = FlexData.parsePixel(value, 0);
                break;
        }
    }

    private void parseFlexFlow(String value) {
        String[] parts = value.trim().split("\\s+");
        for (String part : parts) {
            String s = part.toLowerCase();
            if (s.contains("row") || s.contains("column")) {
                this.direction = FlexDirection.fromString(s);
            } else if (s.contains("wrap")) {
                this.wrap = FlexWrap.fromString(s);
            }
        }
    }

    private void parseGap(String value) {
        String[] parts = value.trim().split("\\s+");
        if (parts.length == 1) {
            gap(FlexData.parsePixel(parts[0], 0));
        } else if (parts.length >= 2) {
            int rGap = FlexData.parsePixel(parts[0], 0);
            int cGap = FlexData.parsePixel(parts[1], 0);
            gap(rGap, cGap);
        }
    }

    private void parsePadding(String value) {
        String[] parts = value.trim().split("\\s+");
        if (parts.length == 1) {
            padding(FlexData.parsePixel(parts[0], 0));
        } else if (parts.length == 2) {
            int vert = FlexData.parsePixel(parts[0], 0);
            int horiz = FlexData.parsePixel(parts[1], 0);
            padding(horiz, vert);
        } else if (parts.length == 3) {
            int top = FlexData.parsePixel(parts[0], 0);
            int horiz = FlexData.parsePixel(parts[1], 0);
            int bottom = FlexData.parsePixel(parts[2], 0);
            padding(top, horiz, bottom, horiz);
        } else if (parts.length >= 4) {
            int top = FlexData.parsePixel(parts[0], 0);
            int right = FlexData.parsePixel(parts[1], 0);
            int bottom = FlexData.parsePixel(parts[2], 0);
            int left = FlexData.parsePixel(parts[3], 0);
            padding(top, right, bottom, left);
        }
    }

    // --- Helper Model Classes ---

    private static class FlexItem {
        final Control control;
        final FlexData data;

        int baseMain;
        int baseCross;
        int targetMain;
        int targetCross;

        int mainMarginStart;
        int mainMarginEnd;
        int crossMarginStart;
        int crossMarginEnd;

        FlexItem(Control control, FlexData data) {
            this.control = control;
            this.data = data;
        }
    }

    private static class FlexLine {
        final List<FlexItem> items = new ArrayList<>();
        int mainSize;
        int crossSize;

        void addItem(FlexItem item, int itemOuterMain, int gap) {
            if (!items.isEmpty()) {
                mainSize += gap;
            }
            items.add(item);
            mainSize += itemOuterMain;
        }
    }

    private static class FlexPlan {
        final List<FlexItem> items;
        final List<FlexLine> lines;

        FlexPlan(List<FlexItem> items, List<FlexLine> lines) {
            this.items = items;
            this.lines = lines;
        }
    }
}
