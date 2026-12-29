# Cyan Kitty

SWT components for touch terminals. Sizes come from the finger, colours from their meaning, and every
component is tested in a running program.

The project is new, the code is not: it has been growing since 2019 inside restaurant point-of-sale programs
and is gathered here as a library of its own.

Java 8, Windows x64, SWT 4.9. While the version is 0.x, names may still change. Changes: [CHANGELOG.md](CHANGELOG.md).

## Modules

| Module | What |
|---|---|
| `cyankitty-theme` | the CSS engine, the theme and its values; sizes are computed from the screen and the finger |
| `cyankitty-components` | buttons, `Card<T>` for the data of one object, a paged tiles viewer for any controls, dialogs and inputs, waiting and steps, layouts, notifications, toasts |
| `cyankitty-web` | web pages inside a window, on the Edge WebView2 of Windows, with the colours and sizes of the theme; a table, a date picker |
| `cyankitty-swtbot` | drives a live SWT program over local HTTP: a server inside it, a Playwright-like client, scenario files |
| `cyankitty-gallery` | the buttons and cards in every variant on one page, runs on its own |
| `cyankitty-test` | UI tests: start the gallery in its own JVM and press what a person would press |

The library does not read settings and does not know the program's data. The program calibrates the finger and
passes it in, with a style sheet of its own if it has one.

```java
Styles.use(Theme.builder(display)       // once, before the first window
        .screen(1920, 1080)
        .finger(67)                     // pixels
        .external(Paths.get("conf/theme.css"))
        .build());

SquareButton pay = new SquareButton(parent, SWT.CENTER);
pay.setText("Pay");
WidgetElement.setCSSClass(pay, "primary");
pay.addListener(SWT.Selection, e -> pay());

Styles.apply(shell);                    // after the controls are made
```

A toggle does not flip itself: its listener calls `setSelection`.

## Style sheets

- `ua/wildwinner/cyankitty/theme/theme.css` - every value, as variables: `--color-accent`, `--text-body`, `--finger`.
- `ua/wildwinner/cyankitty/theme/components.css` - the looks, made of those variables.
- The program's own theme overrides single values; a missing or broken one is taken from the library.

```css
:root { --color-accent: #0067C0; }
.pay { background-color: var(--color-accent); min-height: calc(var(--finger) * 1.5); }
```

Java code holds no colours, fonts or sizes; `NoHardcodeTest` watches that. A component can do everything it
reasonably may, the design system only picks from it.

## Dialogs

```java
class DishDialog extends FormDialog {
    protected void createInputs(Composite area) {
        Composite row = createRow(area);                    // in one line; createColumn(row) for a form of columns
        code = createTextInput(row, "Code");
        price = createTextInput(row, "Price");
        byWeight = createCheckButtonInput(area, "Sold by weight");
    }

    protected String validate() {
        return isNumber(price.getText()) ? null : reject(price, "The price is a number, like 130.00");
    }
}

Messages.use(() -> mainShell);                              // once
Messages.box().question().title("Delete the dish?").cancel().yes("Delete").irreversible().open().yes();
```

A long call, with the windows painted but locked:

```java
RelaxShell relaxShell = new RelaxShell(display, "Kitty 1.0");
Messages.use(relaxShell);                                   // a failure hides it
try {
    relaxShell.during("Printing the Z report", registerThread, () -> register.printZ());
} catch (RegisterException e) {
    Messages.handleException("The Z report", e);
}
```

Inputs stand in a `GridLayout`, padding and gaps come from the sheet. A control of the program's own goes in the frame
of `createField(area, "Title")`. A program with its own styles, texts or plugins makes one subclass of `FormDialog`
and overrides `applyStyles`, `newDateEntry` and the rest there.

## Web pages

```java
WebViewComposite web = new WebViewComposite(parent, SWT.NONE);
web.onEvent("paid", args -> close(args[0]));     // the page calls paid("47"); not on the SWT thread
web.setText(html);                               // may be called at once, waits for the engine
```

A page uses the variables of `theme.css` as they are: `background: var(--color-card)`. Needs the WebView2 runtime
and a 64-bit JVM; without them `addEngineFailedListener` tells to show something else.

A table, or a tree in columns:

```java
WebTable.prewarm(display);                       // once: the first engine takes a second or two
WebTable<Dish> table = new WebTable<>(parent);
table.addColumn("Name", Dish::getName).sortBy(Comparator.comparing(Dish::getName));
table.addColumn("Price", Dish::getPrice).width(6).right().onEdit((dish, text) -> save(dish, text)); // null or what is wrong
table.addCheckColumn("Stop", Dish::isStopped, Dish::setStopped).width(4);
table.setChildren(Dish::getDishes);
table.setInput(dishes);                          // again with fresh objects: the same rows stay open and chosen
```

Code written for JFace keeps its providers; it is a tree when the content provider is one:

```java
WebTableViewer viewer = new WebTableViewer(parent);   // instead of TableViewer and TreeViewer
viewer.setContentProvider(contentProvider);
viewer.setLabelProvider(labelProvider);               // ITableLabelProvider, colours, fonts, images
viewer.addColumn("Dish");
viewer.addColumn("Sum").width(6).right();             // in heights of the text, not in pixels
viewer.setAutoExpandLevel(2);
viewer.getTable().setWrap(true);                      // rows of several lines, for hundreds of rows at most
viewer.setInput(lines);
```

What is not there: items (`TableItem`, `TreeItem`), `add` and `remove` (change the input and `refresh`),
`EditingSupport` (`column.onEdit`), `addTreeListener` (`getTable().addExpandListener`).

The wheel, a finger and a pressed mouse scroll the table. The mouse and the finger belong to the page, SWT does not hear of them. Mouse listeners on the table are silent: use
`addTapListener`, `addSwipeListener`, `addSelectionListener`, and `SWT.MenuDetect` for the right button. `DragSource`,
`DropTarget` and `SWT.DragDetect` do not work either; `addDragSupport` and `addDropSupport` of the viewer throw.

Make a new one for every window: a disposed table gives its page, and the running engine, to the next.
An engine with one table takes about 65 MB of RAM in processes of its own (160 MB committed).

## Build

```
./gradlew test                        all tests; needs a Windows session, moves no mouse and takes no focus
./gradlew :cyankitty-gallery:run      the gallery
  -Dgallery.screen=1024x768 -Dgallery.finger=40    as on that terminal
  -Dswtbot.control=true                            with the test bridge on port 7077
git config core.hooksPath hooks       once per checkout: no commit of code without a new version
./gradlew publishToMavenLocal         for programs that take it from the local Maven repository
```

No jars are kept here, only the two DLLs of the web module: SWT and JFace come from Maven Central, SWTBot from its Eclipse release site.

## A component is done when

1. its colours, fonts and sizes come from the style sheets;
2. a unit test paints every state and compares it with the role, and checks finger, keyboard, disabled and
   the listener that disposes it;
3. it is in the gallery in every variant;
4. a UI test presses it there, on small and large terminals;
5. a bug found by eye first becomes a failing test, then a fix, then a line below.

## What SWT taught us

- `GC` measures text differently once antialiasing is on (GDI+ against GDI). Measure and draw text in the
  same mode, or a button cuts its own label.
- `new GC(image)` has the system font, a paint listener's `GC` has the control's. A test that paints into an
  image must set the font itself.
- `SWT.BOLD` is weight 700. Semibold 600 is the family `Segoe UI Semibold`.
- Smooth corners are the dearest part of painting: draw the shape once and copy it.
- Windows does not paint a window that lies off the desktop. A speed test there measures nothing: count the paints.
- `setRedraw(false)` and `setRedraw(true)` cost far more than the `setFont` between them.
- Font height is in points: pixels x 72 / DPI.

- A WebView2 engine that died keeps showing its last picture and reports no error. Only an answer from the page proves
  it is alive, so `WebViewComposite` asks after every load and starts a new one by itself.
- Never dispose a window while WebView2 is starting in it: the call hangs, and every later page of the program with it.
- JNA holds callbacks weakly: one that nothing in Java refers to stops being called after a garbage collection.

## Not checked yet

The circles of `WarnStepbar` are always 24 pixels, and red of a failed step is Nebula's own: its `Stepbar` allows no other.

Windows scale 125% and 150%, 32-bit SWT, a real touch screen, Windows other than 10.

## Licence

MIT, see [LICENSE](LICENSE). One file is under the Apache License 2.0, see [LICENSE-APACHE](LICENSE-APACHE):
`BaseSquareButton`, changed from the SquareButton of Strategic Network Applications. `cyankitty-web` carries
`webview.dll`, its Java binding and Microsoft's `WebView2Loader.dll`, see [LICENSE-WEBVIEW](LICENSE-WEBVIEW).
