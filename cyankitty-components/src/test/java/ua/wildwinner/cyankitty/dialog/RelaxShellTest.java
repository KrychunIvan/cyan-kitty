package ua.wildwinner.cyankitty.dialog;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.*;
import org.junit.jupiter.api.*;
import ua.wildwinner.cyankitty.theme.Styles;
import ua.wildwinner.cyankitty.theme.Theme;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Waiting, and telling what has failed. */
class RelaxShellTest {

    private static Display display;
    private static ExecutorService background;
    private Shell shell;
    private RelaxShell relax;

    @BeforeAll
    static void openDisplay() {
        background = Executors.newSingleThreadExecutor();
        display = new Display();
        Styles.use(Theme.builder(display).screen(1920, 1080).finger(48).build());
        display.addFilter(SWT.Show, e -> {
            if (e.widget instanceof Shell) {
                ((Shell) e.widget).setLocation(-20_000, -20_000);
            }
        });
    }

    @AfterAll
    static void closeDisplay() {
        background.shutdownNow();
        display.dispose();
    }

    @BeforeEach
    void open() {
        shell = new Shell(display);
        shell.setBounds(-20_000, -20_000, 1000, 700);
        shell.setVisible(true);
        relax = new RelaxShell(display, "Kitty & Co 1.0");
        Messages.use(() -> shell);
        Messages.use(relax);
    }

    @AfterEach
    void close() {
        relax.dispose();
        shell.dispose();
    }

    @Test
    void theLookComesFromTheSheet() {
        assertFalse(relax.isVisible(), "hidden until it is needed");
        assertEquals(Styles.pixels("relax-width"), relax.getShell().getSize().x);
        assertEquals(Styles.pixels("relax-height"), relax.getShell().getSize().y);
        Control[] parts = relax.getShell().getChildren();
        assertEquals(Styles.color("color.accent").getRGB(), parts[0].getBackground().getRGB());
        assertEquals(Styles.color("color.card").getRGB(), parts[1].getBackground().getRGB());
        assertEquals(Styles.pixels("relax-spinner"), ((Composite) parts[0]).getChildren()[0].getSize().x,
                "laid out without a turn of the event loop: a long call may come at once");
        while (display.readAndDispatch()) {
            assertFalse(shell.isDisposed());
        }
        assertFalse(relax.getShell().isLayoutDeferred());
    }

    @Test
    void aLongMessageMakesItHigher() {
        relax.show(String.join(" ", Collections.nCopies(60, "word & word")));
        assertTrue(relax.getShell().getSize().y > Styles.pixels("relax-height"));
        assertTrue(relax.getMessage().startsWith("word & word"));
        relax.show("Short");
        assertEquals(Styles.pixels("relax-height"), relax.getShell().getSize().y);
    }

    @Test
    void whileACallGoesOnTheWindowsAreAliveButLocked() {
        Shell disabled = new Shell(shell);
        disabled.setEnabled(false);
        AtomicInteger ticks = new AtomicInteger();
        AtomicReference<Thread> worker = new AtomicReference<>();
        boolean[] seen = new boolean[2];
        display.timerExec(50, () -> {
            seen[0] = shell.isEnabled();
            seen[1] = relax.isVisible();
            ticks.incrementAndGet();
            throw new IllegalStateException("a stray timer");
        });
        display.timerExec(100, ticks::incrementAndGet);
        relax.during("The Z report is being printed", background, () -> {
            worker.set(Thread.currentThread());
            pause(300);
        });
        assertNotEquals(Thread.currentThread(), worker.get());
        assertEquals(2, ticks.get(), "timers run, a failed one stops nothing");
        assertFalse(seen[0]);
        assertTrue(seen[1]);
        assertTrue(shell.isEnabled());
        assertFalse(disabled.isEnabled(), "what was locked before stays so");
        assertFalse(relax.isVisible());
    }

    private void pause(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @Test
    void whatTheCallThrowsComesOutAsItWas() {
        IOException refusal = new IOException("No paper");
        assertSame(refusal, assertThrows(IOException.class, () -> relax.during("Z", background, () -> {
            throw refusal;
        })));
        assertThrows(IllegalArgumentException.class, () -> relax.during("Z", background, () -> {
            throw new IllegalArgumentException();
        }));
        assertThrows(StackOverflowError.class, () -> relax.during("Z", background, () -> {
            throw new StackOverflowError();
        }));
        assertThrows(RejectedExecutionException.class, () -> relax.during("Z", task -> {
            throw new RejectedExecutionException();
        }, () -> pause(1)));
        assertTrue(shell.isEnabled());
        assertFalse(relax.isVisible());
    }

    /** What the message box says; it is closed at once. */
    private String read(Runnable failure) {
        AtomicReference<String> text = new AtomicReference<>("nothing was told");
        Runnable reader = new Runnable() {
            @Override
            public void run() {
                for (Shell window : display.getShells()) {
                    if (window.getData() instanceof MessageDialog) {
                        MessageDialog dialog = (MessageDialog) window.getData();
                        text.set(collect(dialog.area) + (relax.isVisible() ? "COVERED" : ""));
                        dialog.close();
                        return;
                    }
                }
                display.timerExec(50, this); // not opened yet
            }
        };
        display.timerExec(50, reader);
        failure.run();
        display.timerExec(-1, reader);

        return text.get();
    }

    private String collect(Composite parent) {
        StringBuilder text = new StringBuilder();
        for (Control child : parent.getChildren()) {
            text.append(child instanceof Label ? ((Label) child).getText() + "|"
                    : child instanceof Composite ? collect((Composite) child) : "");
        }

        return text.toString().replace("\r", "");
    }

    @Test
    void anExceptionIsToldWithItsCausesOverAHiddenWaitWindow() {
        relax.show("Wait");
        IOException refusal = new IOException("The receipt is not printed", new IOException("No paper"));
        String told = read(() -> Messages.handleException("Register", new CompletionException(new RuntimeException(refusal))));
        assertTrue(told.contains("Register: The receipt is not printed\nNo paper"), told);
        assertFalse(told.contains("COVERED"), told);
    }

    @Test
    void anExceptionWithoutAMessageIsToldByItsName() {
        String told = read(() -> Messages.handleException(new NullPointerException()));
        assertTrue(told.contains("java.lang.NullPointerException"), told);
    }

    @Test
    void theProgramMayTellInItsOwnWords() {
        relax.show("Wait");
        String told = read(() -> Messages.error(new IOException("errno 5"), "Check the paper"));
        assertTrue(told.contains("Check the paper"), told);
        assertFalse(told.contains("errno"), told);
        assertFalse(told.contains("COVERED"), told);
    }

    @Test
    void aFailureOfABackgroundThreadIsToldToo() {
        relax.show("Wait");
        Thread thread = new Thread(() -> Messages.handleException(new IOException("No connection")));
        String told = read(() -> {
            thread.start();
            while (thread.isAlive()) {
                if (!display.readAndDispatch()) {
                    pause(5);
                }
            }
        });
        assertTrue(told.contains("No connection"), told);
        assertFalse(told.contains("COVERED"), told);
    }

    /** Two taps one after another: the second call starts in the middle of the first and is over sooner. */
    @Test
    void aCallInsideAnotherLeavesTheOuterOneShown() throws Exception {
        List<String> seen = new ArrayList<>();
        CountDownLatch outer = new CountDownLatch(1);
        Executor background = task -> new Thread(task).start();
        display.asyncExec(() -> {
            relax.during("Inner", background, () -> { });
            seen.add(relax.isVisible() + " " + relax.getMessage() + " " + shell.isEnabled());
            outer.countDown();
        });
        relax.during("Outer", background, outer::await);
        assertEquals(Arrays.asList("true Outer false"), seen);
        assertFalse(relax.isVisible());
        assertTrue(shell.isEnabled());
    }
}
