package crossing;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import crossing.Messages.Entry;

/**
 * What all the threads of one run share: the clock, the event log and the stop
 * flag; and helpers for queues. Nothing else is shared: the components talk
 * only through queues (SPEC.md, D1). Copied from the airlock's RunContext.
 * <ul>
 * <li>the clock: {@code start} is final and only read, so it needs no lock;</li>
 * <li>the event log: every access is {@code synchronized} on the list;</li>
 * <li>the stop flag: an {@code AtomicBoolean}, set once by LevelCrossing.stop.</li>
 * </ul>
 */
public final class RunContext {
    /** How long an idle thread waits for a message before it checks whether it must stop. Real time. */
    public static final Duration POLL = Duration.ofMillis(2);
    /** Queue capacity. Each thread has at most a few messages in flight. */
    public static final int QUEUE = 16;

    /** One log line: a message, and when it was logged. */
    public record Logged(long time, Entry entry) {}

    private final long start = System.nanoTime(); // time 0 of the run
    private final List<Logged> trace = new ArrayList<>(); // guarded by itself
    private final AtomicBoolean stop = new AtomicBoolean(false);

    /** The time now, in milliseconds since the start of the run. */
    public long now() {
        return (System.nanoTime() - start) / 1_000_000;
    }

    /** Adds a line to the log, with the time now (read under the lock, so the log is in time order). */
    public void log(Entry entry) {
        synchronized (trace) {
            trace.add(new Logged(now(), entry));
        }
    }

    /** Tells every thread to finish. */
    public void stop() {
        stop.set(true);
    }

    /** Whether the run is over. Each thread checks this at least every POLL. */
    public boolean stopped() {
        return stop.get();
    }

    /** The log, for the tests, once every thread has finished. */
    public List<Logged> trace() {
        synchronized (trace) {
            return List.copyOf(trace);
        }
    }

    /** Sends a message; if the queue is full, waits until there is room or the run is over. */
    public <T> void send(BlockingQueue<T> to, T message) {
        try {
            while (!stopped()) {
                if (to.offer(message, POLL.toNanos(), TimeUnit.NANOSECONDS)) {
                    return;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** A new bounded queue. */
    public static <T> BlockingQueue<T> queue() {
        return new ArrayBlockingQueue<>(QUEUE);
    }

    /** Waits for a message for at most {@code wait}; null if none came. */
    public static <T> T receive(BlockingQueue<T> from, Duration wait) {
        try {
            return from.poll(Math.max(0, wait.toNanos()), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
