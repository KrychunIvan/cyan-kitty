package ua.wildwinner.cyankitty.swtbot.client;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocatorTest {

    /** Two shells as /widgets?format=tsv prints them: a main window with tiles and a login dialog. */
    private static final List<SwtNode> SNAPSHOT = Arrays.stream(new String[]{
            "0\t0\t0\tShell,Decorations,Canvas,Composite,Scrollable,Control\tMain\tvisible,enabled\t\t",
            "1\t0\t1\tSvgSquareButton,BaseSquareButton,Canvas,Composite,Scrollable,Control\tДоставка\tvisible,enabled\t\t",
            "2\t0\t1\tSquareButton,BaseSquareButton,Canvas,Composite,Scrollable,Control\tКава\tvisible,enabled\t\tdata=MenuItem#908285 \"Кава\"",
            "3\t0\t1\tSquareButton,BaseSquareButton,Canvas,Composite,Scrollable,Control\tOK\tenabled\t\t",
            "4\t0\t1\tTable,Composite,Scrollable,Control\t\tvisible,enabled\t1 | Кава\u001F2 | Чай\t",
            "5\t1\t0\tShell,Decorations,Canvas,Composite,Scrollable,Control\tВхід\tvisible,enabled,active\t\t",
            "6\t1\t1\tText,Scrollable,Control\t\tvisible,enabled,focused\t\t",
            "7\t1\t1\tButton,Control\tOK\tvisible\t\t",
    }).map(SwtNode::parse).collect(Collectors.toList());

    private final SwtPage page = SwtPage.connect("http://127.0.0.1:1");

    private static List<Integer> indexes(Locator locator) {
        return locator.resolve(SNAPSHOT).stream().map(node -> node.index).collect(Collectors.toList());
    }

    @Test
    void matchesVisibleControlsBySuperclassTextDataShellAndPosition() {
        assertEquals(Arrays.asList(1, 2), indexes(page.locator("BaseSquareButton")), "hidden #3 is skipped");
        assertEquals(Arrays.asList(7), indexes(page.getByText("OK")));
        assertEquals(Arrays.asList(2), indexes(page.locator("SquareButton").hasData("MenuItem#908285")));
        assertEquals(Arrays.asList(6), indexes(page.locator("Text").inShell("Вхід")));
        assertEquals(Arrays.asList(), indexes(page.locator("Text").inShell("Main")));
        assertEquals(Arrays.asList(2), indexes(page.locator("BaseSquareButton").last()));
        assertEquals(Arrays.asList(), indexes(page.locator("BaseSquareButton").nth(5)));
        assertEquals(Arrays.asList(5), indexes(page.shell("Вхід")));
    }

    @Test
    void parsesItemsAndFlags() {
        SwtNode table = SNAPSHOT.get(4);
        assertEquals(Arrays.asList("1 | Кава", "2 | Чай"), table.items);
        assertEquals("Table", table.type());
        SwtNode button = SNAPSHOT.get(7);
        assertEquals(false, button.enabled());
        assertEquals("", button.data);
    }
}
