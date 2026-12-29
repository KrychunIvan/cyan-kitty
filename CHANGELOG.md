# Changes

One version for all modules, X.Y.Z, in `gradle.properties`. Z - a fix or an addition; Y - something a program
must change its code for; X - only by the owner's decision. While X is 0 nothing is promised yet.

## 0.3.7

- A dialog stands above the touch keyboard of Windows (TabTip) and comes back when it is closed; what does not fit is
  scrolled to the input.
- No button of a dialog has the focus until Tab: a frame is noise on a touch screen. Enter still presses the main button, but
  not an irreversible one: a scanner sends Enter after a code.
- The frame of the focus goes along the edge of a button, dark with a light line inside, as in WinUI: seen on any fill. It was a
  dotted line inside. It comes only after a key, not after a tap.
- Toasts: signs of our own, `Toasts.success`, a long text goes on below (`--toast-width`).
- A tap on a toast could press the button under it: the toast was gone before the finger was lifted.
- Notifications stand in the upper right corner, the lower one has the main button of a screen. Three at most, the others
  wait and are counted. They have the soft shadow of Windows and leave no hidden window behind. The card is white, it was
  grey; the sign on the yellow stripe is brown, it was white.
- The last line of a notification was cut when the text was a little longer than a line. A long title goes on below.
- A background picture of a button covered its round corners, and a tiled one failed to paint on a wide button.
- `TilesViewer` squeezed a `PhotoButton` below its least width and showed the grey of the system between the tiles.
- A toggle takes a quick second tap, too: it was lost, and the toggle stayed as it was.
- A list of `DropDown` that fits neither below its field nor above was opened beyond the edge of the screen. It is lower now.
- `TextInputDialog` tells what is wrong under the input, its button was dead without a word.
- `CountdownDialog` swallowed what its action threw. Now it is shown and logged.
- A disabled button has a thin border (`--color-disabled-border`), it melted into the background.
- Inputs are 2.35 texts high (`--field`), as in WinUI. They were as high as a button, a whole finger.
- `NumberSpinner`: the number is on the left, as in any input, both signs flat on the right, as in WinUI, in the very middle of their buttons. They were plates of
  different colours at the two ends. An empty disabled `CheckBox`
  has a frame that is seen.
- `NumberSpinner` counts every quick tap, it dropped every one but the first (`SquareButton.setEveryTap`).
- `RelaxShell.during` inside another one hid the window of the outer call, and the program stood locked without a word.
- `BusySpinner` was a white square on anything but a white card. The background it stands on goes on under it.
- The gallery drew the texts of a `Card` on patches of the colour of the page.
- SWTBot bridge: a program with it stayed in the memory after its window was closed.
- SWTBot bridge: `/screenshot?crop=N` captures the window that control is in, a notification too.
- The gallery shows `SvgSquareButton`, `TilesViewer`, `TextInputDialog` and `IntegerInputDialog` as well.

## 0.3.6

- Dialogs, lists of `DropDown` and other pickers and the calendar have the soft shadow of Windows (`WindowShadow.add` for
  a shell of yours). The lists had a hard one. On Windows 11 the corners are round, too.
- A toast took a picture of the screen for its corners and shadow: what changed under it stayed old around it. Now the
  system lays it over the live screen (`LayeredWindow`), with smooth corners and a softer shadow.
- Dialogs, inputs and toasts have the spacing of WinUI 3: 24 px inside a dialog, 12 under its title and between the rows,
  8 from an input to its caption and error (`--input-gap`), 16 at the sides of a toast. A dialog is 40 letters wide, a wide
  one 54, whatever the screen is.
- Only the main button of a dialog is bold. It is blue in a failure and a warning too: red is for what cannot be undone. The
  colours of a dialog are those of the theme, they were grey. The sign of a failure stands beside the title
  (`--dialog-sign`). `.primary-error`, `.primary-warning` and `--color-dialog-on-warning` are gone.
- `CheckBox` breaks a text that does not fit into lines, it was cut.
- SWTBot bridge: a shell with nothing but a table in it, as a list is, was taken for a native message box.
- A tap on the text or the icon of a toast closes it, not only one on its margin.
- A new toast took the place of one still shown, after another had been closed.

## 0.3.5

- A `WebTable` is scrolled by a pressed mouse too, and rolls on when let go: some touch screens report a finger as a mouse.
- No white page while a long `WebTable` is dragged by its scroll bar: the rows seen before stay until the new ones come.

## 0.3.4

- `WebTableViewer`, a `WebTable` in place of the `TableViewer` and the `TreeViewer` of JFace: the same content and label
  providers, filters, comparators, listeners. Colours, fonts, images and marked parts of a text come from the label
  provider. A row inside a closed one is opened up to when it is chosen, as in JFace.
- `WebTable`: rows as high as their texts (`setWrap`), several chosen rows, every tap with its row and column, a finger
  drawn along a row, a context menu, a font of the person, the header and single columns taken away, siblings of a row,
  scrolling by rows, passwords typed unseen, `edit` from the program.
- After a tap in a `WebTable` the keys go to the program again, not to the page: shortcuts and scanners are heard.
- New variable `--color-row-odd`, the same as a card until a program sets it.

## 0.3.3

- `WebTable`, a table or a tree in columns, drawn by a page: sorting, ticks, a value edited in its place, pages, columns that
  give way on a narrow screen. The rows are kept in Java, the page asks for those near. A closed table leaves its
  engine to the next one.
- `pushData` and `WebViewAdapter` send messages instead of scripts. The engine kept the text of every script for good:
  600 pushes of 0.7 MB took 1.7 GB, now the memory is given back. The data has to be JSON, not any JavaScript.
- A page that answered before the sending was over was taken for dead, and its engine restarted.

## 0.3.2

- New package `progress`, from ARM: `BusySpinner`, a turning arc, and `WarnStepbar`, the `Stepbar` of Nebula with a mark
  for a step passed with a warning. Needs `org.eclipse.nebula.widgets.stepbar`.
- `RelaxShell`, "please wait" over everything. `during` runs a long call in the background, keeps the windows painted and
  locked, and gives back what the call throws.
- `Messages.handleException` and `Messages.error(cause, message)`: the user is told, the log gets the trace,
  the wait window gives way (`Messages.use(relaxShell)`).
- `DateRangeInputDialog`, `NumberRangeInputDialog`, `SquareButtonColorsDialog`, `createMultiColorsSquareButtonInput`.
  Opened a second time, the colours start from the last choice; in WWP they started from the first ones.
- `StyledDialog` with `createBox`: white cards on grey. `ModalFrame` is one of them.
- Any `SquareButton` has a badge, not only `PhotoButton`.
- `Styles.color(RGB)`; in the theme `--spinner` and `--relax-*`.

## 0.3.1

- New module `cyankitty-web`, carried over from `shared/web` of WWP: a page of Edge WebView2 inside an SWT window
  (`WebViewComposite`), state and actions between the page and the program (`WebViewAdapter`), a popup and a date picker.
- Every page has the variables of the theme, so `var(--color-accent)` means the same in a page and in SWT.
- The date picker takes its colours, sizes and font from the theme, its language from the system.
- Fixed on the way: a page loaded right after a function was added could open deaf to the program and cost a restart
  of the engine; a function added while the engine was starting was lost; `evaluate` could lose its answer and gave
  quotes and line breaks back escaped; empty arguments of a call could disappear; the date picker opened without a date
  stayed on the last one instead of today; a window closed while its engine was starting blocked the next ones, and every
  closed engine left a thread behind.
- Dialogs, package `dialog`, from `FormDialog` of WWP and ARM: `FormDialog` (title, inputs, bar of buttons, dimming, Esc
  and Enter), `MessageDialog` and `Messages` instead of the native box, `ModalFrame`, `TextInputDialog`,
  `IntegerInputDialog`, `DoubleInputDialog`. `CountdownDialog` looks like them and speaks the language of the system.
- Inputs, package `input`: `Field` (caption, frame, error below), `CheckBox`, `DropDownViewer`, `NumberSpinner`,
  `RadioButtons`, `DateEntry`; `WebDateEntry` of `cyankitty-web`, which now needs `cyankitty-components`.
- Dialogs look as they do in ARM: captions on the left (`caption-width` of `Field`, 0 puts them above), a bold title, a grey
  bar, a red or amber main button when something is wrong.
- New in the theme: `--field`, `--check-box`, `--color-dialog-*`, `--dialog-*`, `--operation-*`, `--message-width`,
  `--color-shade`, `--shade-alpha`.
- `SvgSquareButton` colours the whole icon, lines too, and only its own: buttons with the same `SvgDocument` could take the
  colour of each other. No reflection any more.
- The test bridge took an empty shell for a native message box.
- `Theme.toCss()`. A tap of the test client on a page clicks inside the page.

## 0.3.0

- Packages `builder` and `helper` are one now, `support`; `VoidCallable` and `ThrowingSupplier` moved there from `utils.functional`.
- `SquareButtonSelectionObservable` moved to the package `squarebutton`.
- `Tile` is called `PhotoButton`, package `photobutton`.
- New: `Card<T>`, a container that shows one object. It draws the frame, keeps the states and catches taps and long
  taps on anything inside.
- `TilesViewer<C>` and `CachedTilesViewer<C>` lay out any control, not only buttons; write `TilesViewer<SquareButton>`
  where it was `TilesViewer`.
- `FlexLayout` and `FlexData` are only in the package `flex`, their doubles above it are gone.
- `notification.css` and `NotificationStyle.fromCss` are gone: colours and fonts of notifications are the variables
  `--color-notification-*` and `--notification-*font` of the theme, so a program can change them. Their icons and texts lie together.
- Styling is five times faster: 40 photo buttons in 12 ms instead of 65.
- A font written for a state (`:hover { font-weight: bold; }`) no longer stays at rest. States have no font of
  their own.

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
