# Cyan Kitty

A Java (SWT) component library for programs that people work in with a finger: restaurant tills, waiter terminals,
kiosks on Windows. Sizes come from the finger, colours from their meaning, and components are tested by pressing
them in a running program.

![The same form on two terminals](docs/images/one-form-two-terminals.png)

*One form, one code: a 1920x1080 terminal with a finger of 67 pixels, and 1024x768 with 40.*

The project is new, the code is not: it has been growing since 2019 inside restaurant point-of-sale programs
and is gathered here as a library of its own.

Java 8, Windows x64, SWT 4.9. While the version is 0.x, names may still change. Changes: [CHANGELOG.md](CHANGELOG.md).

## What it is for

SWT gives a Java program the native controls of Windows. They were made for a mouse and an office desk; a till stands
in a noisy hall and is pressed in a hurry. This is what the library adds:

| The trouble | What is done about it |
|---|---|
| A button right on one screen is tiny on another | The program measures the finger once; heights, fonts and gaps are computed from it and the screen |
| A native button stays a grey rectangle | `SquareButton`, `PhotoButton`, `Card<T>`: round corners, photos, badges, states, all drawn by SWT |
| Colours and fonts are scattered over the code | They live in CSS with variables and `calc()`. A program changes the look with a file, without a build |
| A nervous second tap presses the button twice | It is dropped; toggles and steppers, where it is meant, take it |
| The touch keyboard covers the input | The dialog moves above it and comes back |
| A long call to a printer or a register looks like a hang | `RelaxShell` keeps the windows painted and locked, says what is going on and hands back the error |
| Native tables are hard to style, and sorting thousands of rows in a `TableViewer` is slow | `WebTable`, with a `WebTableViewer` that takes the JFace providers you already have |
| A user interface is checked by hand | A test bridge finds and presses the controls of the live program, with no mouse and no focus taken |

![Tiles and cards](docs/images/tiles.png)

![A question and a notification](docs/images/messages.png)

## Why Java and not a self-hosted web app

The usual advice today: put a server in the restaurant, open a page on every terminal. For a till I choose a Java program.

- **A till is mostly hardware.** Receipt printers, fiscal registers, scanners, a cash drawer. A page reaches them only through
  the server or through an agent installed on the terminal, and with an agent there is a program to install again. A Java
  program talks to them itself and knows at once that the paper is out.
- **It is fast.** A tap is handled in the same process, with no request to a server and no page to lay out: a row of a native table
  is chosen in 2.4 ms, forty photo buttons are repainted in under 50.
- **Memory is in our hands.** The heap has a limit we set, pictures are loaded once at the size they are shown and freed when we
  say so. How much a browser tab takes is decided by the browser, and an old terminal has little to give.
- **One program instead of two.** A web app is a server, a page, and an API between them, with sessions, versions and
  a state kept in two places. For a dozen terminals in one building that is a lot of work that no guest and no waiter sees.
- **Its best side we have already.** Nothing to install on terminals, one place to update: a Windows server with remote
  sessions gives that to a desktop program too.
- **The screen is ours.** Windows, focus, the touch keyboard, the keys a scanner sends: a page gets as much of them as
  the browser allows, and the browser is updated by somebody else.
- **The programs exist.** Years of working SWT code can take a new look screen by screen, instead of being written again.

What it costs: Windows only, and rich layout and animation are harder than in a browser. Where people come with devices of their own,
a guest's phone, a courier, an owner at home, a web app is the right choice, and this library is not for it.

### And HTML inside the program?

Yes, where it is better: big tables, the calendar, rich layout. `cyankitty-web` shows such pages in an SWT window with
the same colours and sizes. In our measurement, 13 000 rows were sorted and shown in 17 ms by `WebTable` and in about 700 ms
by an ordinary `TableViewer` (15 ms with `SWT.VIRTUAL`, but with the native look); choosing one row was the other way
round, 18 ms against 2.4.

Not everywhere, because the engine costs about two seconds at the first start and about 60 MB of RAM in every session, and can
die while its last picture stays on the screen. Bills, payments, dialogs and failures should not depend on it: they are
plain SWT.

![A table drawn by a page](docs/images/table.png)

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
