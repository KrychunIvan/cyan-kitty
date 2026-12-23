# Changes

One version for all modules, X.Y.Z, in `gradle.properties`. Z - a fix or an addition; Y - something a program
must change its code for; X - only by the owner's decision. While X is 0 nothing is promised yet.

## 0.2.0

Built on the code of `modern-ui` and `shared/css` of WWP and of the ARM theme instead of a new one.

- Packages `ua.wildwinner.cyankitty`.
- The look is CSS: `theme.css` holds the values, `components.css` the looks, `Styles` applies them. Added to the
  engine: variables, `calc()`, `min()`, `max()`, `@media`, font sizes in real pixels, layouts' padding and gap.
- `SquareButton` and `SvgSquareButton` instead of `Button`; `Tile` stands on `SquareButton`.
- Carried over: flex, form builders, `TilesViewer`, notifications, toasts, SVG, the switch style.
- `ViewerComparatorHelper` is gone: use `new ModelComparator<>(Comparator.comparing(..))`, and the plain
  `Comparator` for streams.
- `AdaptiveRowComposite` and MigLayout are gone: use `new FlexComposite(parent, style).row().wrap().gap(5)`.

Different from `modern-ui`:

- `font-size: 12px` is 12 pixels, it was 12 points;
- when a key is written twice, the last rule wins;
- hover colours work, they were ignored;
- a button without a style sheet has the system colours;
- `Styles.use(theme)` must be called before the first window.

## 0.1.0

- Theme: colour roles, text roles, sizes from the finger.
- `Button`: the constructor and the names of the native one; image on any side, background image, wrap,
  alignment, toggle, corner radius, own looks.
- `Tile`: photo, name, note, badge; 40 tiles repaint in under 50 ms.
- SWTBot bridge, gallery, UI tests.
