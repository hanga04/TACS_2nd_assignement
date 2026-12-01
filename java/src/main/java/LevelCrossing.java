package crossing;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.BlockingQueue;

import crossing.Messages.BarrierIn;
import crossing.Messages.BarrierOut;
import crossing.Messages.Entry;
import crossing.Messages.LightsMode;
import crossing.Messages.Motion;

/**
 * The barrier controller (state machine M2, SPEC.md, section 3.3), as an
 * active object. It owns the barriers, and counts the trains near the
 * crossing: it lowers the barriers on the first request, and raises them only
 * when the count is back to 0 (D2). {@link #onInput} only decides;
 * {@link #run} is its thread, and keeps its timer.
 */
public final class BarrierController {
    // Required times (SPEC.md, section 2.2).
    public static final long BARRIER_TIMEOUT = 6_000; // P3
    public static final long DOWN_LIMIT = 6_000; // P1
    public static final long REOPEN_LIMIT = 6_000; // P4

    public enum State { Up, Lowering, Down, Raising, Fault }

    private final long timeout;
    private State state = State.Up;
    private int near = 0; // trains near the crossing

    /** {@code timeout} is BARRIER_TIMEOUT, or shorter when a test runs faster than real time (D9). */
    public BarrierController(long timeout) {
        this.timeout = timeout;
    }

    public State state() {
        return state;
    }

    // Implements: P1, P2, P3, P4
    public List<BarrierOut> onInput(BarrierIn input) {
        switch (state) {
            case Up:
                if (input == BarrierIn.Request) { // T3
                    near = 1;
                    state = State.Lowering;
                    return List.of(new BarrierOut.Lights(LightsMode.Flashing), new BarrierOut.Motor(Motion.Lower),
                            new BarrierOut.StartTimer(timeout));
                }
                break;
            case Lowering:
                if (input == BarrierIn.Request) { // T4
                    near += 1;
                    return List.of();
                }
                if (input == BarrierIn.Lowered) { // T5
                    state = State.Down;
                    return List.of(new BarrierOut.StopTimer());
                }
                if (input == BarrierIn.Timeout) { // T11
                    state = State.Fault;
                    return List.of(new BarrierOut.Alarm());
                }
                break;
            case Down:
                if (input == BarrierIn.Request) { // T6
                    near += 1;
                    return List.of();
                }
                if (input == BarrierIn.Release) {
                    near -= 1;
                    if (near > 0) { // T7: another train is still near
                        return List.of();
                    }
                    state = State.Raising; // T8: the last train has left
                    return List.of(new BarrierOut.Motor(Motion.Raise), new BarrierOut.StartTimer(timeout));
                }
                break;
            case Raising:
                if (input == BarrierIn.Raised) { // T9
                    state = State.Up;
                    return List.of(new BarrierOut.StopTimer(), new BarrierOut.Lights(LightsMode.Off));
                }
                if (input == BarrierIn.Request) { // T10
                    near = 1;
                    state = State.Lowering;
                    return List.of(new BarrierOut.Motor(Motion.Lower), new BarrierOut.StartTimer(timeout));
                }
                if (input == BarrierIn.Timeout) { // T12
                    state = State.Fault;
                    return List.of(new BarrierOut.Alarm());
                }
                break;
            case Fault: // latched (D7)
                break;
        }
        return List.of(); // ignored (D6)
    }

    /**
     * The barrier controller's thread. Its timer is a deadline, checked while
     * it waits for messages (D5).
     */
    public static void run(long timeout, BlockingQueue<BarrierIn> inbox, BlockingQueue<BarrierOut> hardware,
                           RunContext context) {
        BarrierController machine = new BarrierController(timeout);
        Long deadline = null; // in System.nanoTime(); null when the timer is not running
        while (!context.stopped()) {
            Duration wait = RunContext.POLL;
            if (deadline != null) {
                Duration left = Duration.ofNanos(deadline - System.nanoTime());
                wait = left.compareTo(wait) < 0 ? left : wait;
            }
            BarrierIn input = RunContext.receive(inbox, wait);
            if (input == null) {
                if (deadline == null || System.nanoTime() < deadline) {
                    continue;
                }
                deadline = null;
                input = BarrierIn.Timeout;
            }
            if (input != BarrierIn.Request && input != BarrierIn.Release) { // those are logged by the tracks
                context.log(new Entry.BarIn(input));
            }
            for (BarrierOut out : machine.onInput(input)) {
                context.log(new Entry.BarOut(out));
                switch (out) {
                    case BarrierOut.Lights l -> context.send(hardware, out);
                    case BarrierOut.Motor m -> context.send(hardware, out);
                    case BarrierOut.Alarm a -> context.send(hardware, out);
                    case BarrierOut.StartTimer t -> deadline = System.nanoTime() + Duration.ofMillis(t.ms()).toNanos();
                    case BarrierOut.StopTimer t -> deadline = null;
                }
            }
        }
    }
}
