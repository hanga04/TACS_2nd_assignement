package crossing;

import java.util.concurrent.BlockingQueue;

import crossing.Messages.BarrierIn;
import crossing.Messages.BarrierOut;
import crossing.Messages.Motion;

/**
 * Fake hardware of the barriers, on its own thread: the motor, the "lowered"
 * and "raised" sensors, the lights and the siren. It is part of the system,
 * where a driver would be (SPEC.md, D3).
 */
public final class BarrierHardware {
    private BarrierHardware() {}

    /** How long the barriers usually take to move. */
    public static final long TRAVEL = 4_000;

    /**
     * The fake hardware's settings.
     *
     * @param travel how long the barriers take to move
     * @param stuck  which movement (1 for the first, lowerings and raisings counted together) is never
     *               confirmed; 0 for none
     */
    public record Config(long travel, int stuck) {}

    /**
     * The hardware's thread. It confirms each movement {@code travel} after the
     * latest motor command, unless that movement is the stuck one; a new
     * command replaces the movement under way. Lights and siren: nothing to do
     * in the fake, since the controller's log already shows them.
     */
    public static void run(Config config, BlockingQueue<BarrierOut> inbox, BlockingQueue<BarrierIn> controller,
                           RunContext context) {
        long due = -1; // when the sensor confirms the movement under way; -1 if none
        BarrierIn sensor = null; // what it will say
        int moves = 0;
        while (!context.stopped()) {
            if (due >= 0 && context.now() >= due) {
                context.send(controller, sensor);
                due = -1;
            }
            BarrierOut command = RunContext.receive(inbox, RunContext.POLL);
            if (command instanceof BarrierOut.Motor m) {
                moves += 1;
                due = -1;
                if (moves != config.stuck()) {
                    due = context.now() + config.travel();
                    sensor = m.motion() == Motion.Lower ? BarrierIn.Lowered : BarrierIn.Raised;
                }
            }
        }
    }
}
