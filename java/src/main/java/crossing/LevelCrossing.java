package crossing;

import java.util.List;
import java.util.concurrent.BlockingQueue;

import crossing.Messages.BarrierIn;
import crossing.Messages.BarrierOut;
import crossing.Messages.Track;
import crossing.Messages.TrackIn;

/**
 * The system: the two track controllers, the barrier controller and the
 * barrier hardware, the four active objects of SPEC.md, section 3.1.
 * {@link #start} creates their queues and starts their threads: it is the
 * communication diagram in code. It knows nothing of the scenario.
 */
public final class LevelCrossing {
    private final List<BlockingQueue<TrackIn>> sensors;
    private final List<Thread> threads;
    private final RunContext context;

    private LevelCrossing(List<BlockingQueue<TrackIn>> sensors, List<Thread> threads, RunContext context) {
        this.sensors = sensors;
        this.threads = threads;
        this.context = context;
    }

    /**
     * Starts the four threads. {@code barrierTimeout} is usually
     * BarrierController.BARRIER_TIMEOUT (D9); {@code hardware} is the fake
     * hardware's settings.
     */
    public static LevelCrossing start(long barrierTimeout, BarrierHardware.Config hardware, RunContext context) {
        List<BlockingQueue<TrackIn>> tracks = List.of(RunContext.queue(), RunContext.queue()); // track A's, B's inbox
        BlockingQueue<BarrierIn> barrier = RunContext.queue(); // the barrier controller's inbox
        BlockingQueue<BarrierOut> motor = RunContext.queue(); // the hardware's inbox
        List<Thread> threads = List.of(
                new Thread(() -> TrackController.run(Track.A, tracks.get(0), barrier, context)),
                new Thread(() -> TrackController.run(Track.B, tracks.get(1), barrier, context)),
                new Thread(() -> BarrierController.run(barrierTimeout, barrier, motor, context)),
                new Thread(() -> BarrierHardware.run(hardware, motor, barrier, context)));
        threads.forEach(Thread::start);
        return new LevelCrossing(tracks, threads, context);
    }

    /** The inbox of a track's controller, where its sensors put Approach and Exit. */
    public BlockingQueue<TrackIn> sensors(Track track) {
        return sensors.get(track.ordinal());
    }

    /** Ends the run, and waits for the threads to finish. */
    public void stop() {
        context.stop();
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
