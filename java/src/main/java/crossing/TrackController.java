package crossing;

import java.util.Optional;
import java.util.concurrent.BlockingQueue;

import crossing.Messages.BarrierIn;
import crossing.Messages.Entry;
import crossing.Messages.Track;
import crossing.Messages.TrackIn;
import crossing.Messages.TrackOut;

/**
 * One track's controller (state machine M1, SPEC.md, section 3.3), as an
 * active object. {@link #onInput} only decides; {@link #run} is its thread.
 */
public final class TrackController {
    public enum State { Idle, Near }

    private State state = State.Idle;

    public State state() {
        return state;
    }

    // Implements: P1, P2 (the barrier controller is told of every train)
    public Optional<TrackOut> onInput(TrackIn input) {
        switch (state) {
            case Idle:
                if (input == TrackIn.Approach) { // T1
                    state = State.Near;
                    return Optional.of(TrackOut.Request);
                }
                break;
            case Near:
                if (input == TrackIn.Exit) { // T2
                    state = State.Idle;
                    return Optional.of(TrackOut.Release);
                }
                break;
        }
        return Optional.empty(); // ignored (D6): Approach in Near, Exit in Idle
    }

    /** The track controller's thread: it reads its sensors' inbox and tells the barrier controller. */
    public static void run(Track track, BlockingQueue<TrackIn> inbox, BlockingQueue<BarrierIn> barrier,
                           RunContext context) {
        TrackController machine = new TrackController();
        while (!context.stopped()) {
            TrackIn input = RunContext.receive(inbox, RunContext.POLL);
            if (input == null) {
                continue;
            }
            context.log(new Entry.In(track, input));
            machine.onInput(input).ifPresent(out -> {
                context.log(new Entry.Out(track, out)); // logged once, here, by the sender
                context.send(barrier, out == TrackOut.Request ? BarrierIn.Request : BarrierIn.Release);
            });
        }
    }
}
