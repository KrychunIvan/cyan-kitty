package ua.wildwinner.cyankitty.swtbot.server;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.eclipse.swt.widgets.Display;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Finds UI lags the request timing cannot see: paint/layout after a handler returns, a dialog being
 * built, a DB query on the UI thread. A daemon thread posts an empty {@code asyncExec} heartbeat and
 * measures how long it takes to come back — that delay IS the freeze the user feels.
 *
 * <p>The stack of the offender is captured <b>while the UI thread is still stuck</b>: sampled after
 * the beat returns it is already unwound and names nothing. A modal dialog's nested event loop keeps
 * dispatching, so open dialogs produce no false stalls — only genuine blocking does.
 */
class UiThreadWatchdog {

    private static final Logger log = LoggerFactory.getLogger(UiThreadWatchdog.class);

    private static final long BEAT_PERIOD_MS = 50;
    /** A beat unanswered this long means the app is gone/hopeless — record it and stop waiting. */
    private static final long MAX_WAIT_MS = 60_000;
    private static final int HISTORY = 50;
    /** Deep enough that a class-loading stall (a long chain of JVM frames) still reaches the
     *  application frame that triggered it — that frame is the answer, the rest is noise. */
    private static final int STACK_FRAMES = 40;

    /**
     * One recorded freeze: when it started, how long the UI thread was unresponsive, and where it
     * spent that time. A long freeze is one contiguous stall, so a single sample would name only the
     * frame it happened to land on — the whole stall is sampled instead and the frames are counted.
     */
    static final class Stall {

        private final long sinceStartMs;
        private final long durationMs;
        private final int samples;
        private final List<Map.Entry<String, Integer>> hotFrames;

        Stall(long sinceStartMs, long durationMs, int samples, List<Map.Entry<String, Integer>> hotFrames) {
            this.sinceStartMs = sinceStartMs;
            this.durationMs = durationMs;
            this.samples = samples;
            this.hotFrames = hotFrames;
        }

        String headline() {
            return "+" + sinceStartMs + "ms " + durationMs + "ms " + hottest();
        }

        private String hottest() {
            return hotFrames.isEmpty() ? "<no stack>" : hotFrames.get(0).getKey();
        }

        String describe() {
            StringBuilder sb = new StringBuilder(headline());
            sb.append("\n  ").append(samples).append(" sample(s):");
            for (Map.Entry<String, Integer> frame : hotFrames) {
                sb.append("\n    ").append(frame.getValue()).append('/').append(samples)
                        .append("  ").append(frame.getKey());
            }
            return sb.toString();
        }
    }

    private final Display display;
    private final LongSupplier thresholdMs;
    private final Deque<Stall> stalls = new ArrayDeque<>();

    private volatile boolean running;
    private Thread thread;
    private long startedAtMs;

    UiThreadWatchdog(Display display, LongSupplier thresholdMs) {
        this.display = display;
        this.thresholdMs = thresholdMs;
    }

    void start() {
        startedAtMs = System.currentTimeMillis();
        running = true;
        thread = new Thread(this::loop, "swtbot-ui-watchdog");
        thread.setDaemon(true);
        thread.start();
        log.debug("SWTBot UI watchdog started: beat every " + BEAT_PERIOD_MS + "ms, stall threshold "
                + thresholdMs.getAsLong() + "ms");
    }

    void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
    }

    synchronized List<Stall> snapshot() {
        return new ArrayList<>(stalls);
    }

    synchronized void reset() {
        stalls.clear();
    }

    private void loop() {
        while (running) {
            if (display.isDisposed()) {
                return;
            }
            CountDownLatch beat = new CountDownLatch(1);
            long posted = System.nanoTime();
            try {
                display.asyncExec(beat::countDown);
            } catch (RuntimeException e) { // display disposed between the check and the post
                return;
            }
            if (!await(beat, thresholdMs.getAsLong())) {
                recordStall(beat, posted);
            }
            try {
                Thread.sleep(BEAT_PERIOD_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void recordStall(CountDownLatch beat, long postedNanos) {
        Map<String, Integer> counts = new HashMap<>();
        count(counts, captureUiStack());
        int samples = 1;
        while (!await(beat, BEAT_PERIOD_MS)
                && TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - postedNanos) < MAX_WAIT_MS) {
            count(counts, captureUiStack());
            samples++;
        }
        long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - postedNanos);
        List<Map.Entry<String, Integer>> hotFrames = new ArrayList<>(counts.entrySet());
        hotFrames.sort(Map.Entry.<String, Integer>comparingByValue().reversed());
        Stall stall = new Stall(System.currentTimeMillis() - startedAtMs - durationMs, durationMs,
                samples, hotFrames);
        synchronized (this) {
            if (stalls.size() == HISTORY) {
                stalls.removeFirst();
            }
            stalls.addLast(stall);
        }
        log.warn("SWTBot UI watchdog: UI thread stalled " + stall.headline());
    }

    private static final Pattern LIBRARY = Pattern.compile("^(java|javax|sun|com\\.sun|org\\.eclipse)\\.");

    /**
     * The frame worth counting: the first application frame, falling back to the topmost one. A
     * stall always ends in SWT/JVM internals — the caller above them is what has to be fixed.
     */
    private static void count(Map<String, Integer> counts, List<String> stack) {
        if (stack.isEmpty()) {
            return;
        }
        counts.merge(stack.stream().filter(frame -> !LIBRARY.matcher(frame).find())
                .findFirst().orElse(stack.get(0)), 1, Integer::sum);
    }

    private List<String> captureUiStack() {
        Thread ui;
        try {
            ui = display.getThread();
        } catch (RuntimeException e) { // display disposed while the app shuts down
            return Collections.emptyList();
        }
        if (ui == null) {
            return Collections.emptyList();
        }
        return Arrays.stream(ui.getStackTrace()).limit(STACK_FRAMES)
                .map(StackTraceElement::toString).collect(Collectors.toList());
    }

    private static boolean await(CountDownLatch latch, long millis) {
        try {
            return latch.await(millis, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
