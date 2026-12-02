package crossing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import crossing.Messages.BarrierOut;
import crossing.Messages.Entry;
import crossing.Messages.Track;
import crossing.Messages.TrackIn;
import crossing.RunContext.Logged;

/**
 * The test driver (TEST.md, section 3.2): reads a scenario file, and plays
 * its trains. The trains are the environment, not part of the system: at each
 * train's time the driver puts {@code Approach} in its track controller's
 * inbox, and {@code through} later it puts {@code Exit}.
 */
public final class ScenarioRunner {
    private ScenarioRunner() {}

    /** Default time from a train's approach sensor to its exit sensor. */
    public static final long THROUGH = 11_000;
    /** A run ends this long after the last train event. */
    public static final long QUIET = 14_000;

    /** One train: when it passes the approach sensor, and on which track. */
    public record Train(long start, Track track) {}

    /** What happens in one run (format: TEST.md, section 3.3). */
    public record Scenario(List<Train> trains, long through, long travel, int stuck) {

        public static Scenario parse(String text) {
            List<Train> trains = new ArrayList<>();
            long through = THROUGH, travel = BarrierHardware.TRAVEL;
            int stuck = 0;
            String[] lines = text.split("\n", -1);
            for (int n = 0; n < lines.length; n++) {
                String line = lines[n].split("#", -1)[0].trim(); // drop the comment
                if (line.isEmpty()) {
                    continue;
                }
                String[] w = line.split("\\s+");
                try {
                    if (w.length == 6 && w[0].equals("train") && w[2].equals("at") && w[4].equals("on")) {
                        trains.add(new Train(Long.parseLong(w[3]), Track.valueOf(w[5].toUpperCase())));
                    } else if (w.length == 3 && w[1].equals("=") && w[0].equals("through")) {
                        through = Long.parseLong(w[2]);
                    } else if (w.length == 3 && w[1].equals("=") && w[0].equals("travel")) {
                        travel = Long.parseLong(w[2]);
                    } else if (w.length == 3 && w[1].equals("=") && w[0].equals("stuck")) {
                        stuck = Integer.parseInt(w[2]);
                    } else {
                        throw new IllegalArgumentException();
                    }
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("line " + (n + 1) + ": cannot read \"" + line + "\"", e);
                }
            }
            return new Scenario(List.copyOf(trains), through, travel, stuck);
        }
    }

    /** A sensor event: when, on which track, and which sensor. */
    private record Event(long time, Track track, TrackIn input) {}

    /**
     * Plays a scenario on real threads, {@code speed} times faster than real
     * time, and returns the log in the scenario's time. Every time given to
     * the crossing is divided by {@code speed}; the times in the log, and the
     * timer durations, are multiplied back.
     */
    public static List<Logged> run(Scenario scenario, long speed) {
        List<Event> events = new ArrayList<>();
        for (Train t : scenario.trains()) {
            events.add(new Event(t.start() / speed, t.track(), TrackIn.Approach));
            events.add(new Event((t.start() + scenario.through()) / speed, t.track(), TrackIn.Exit));
        }
        events.sort(Comparator.comparingLong(Event::time));

        RunContext context = new RunContext();
        LevelCrossing crossing = LevelCrossing.start(BarrierController.BARRIER_TIMEOUT / speed,
                new BarrierHardware.Config(scenario.travel() / speed, scenario.stuck()), context);
        long last = 0;
        for (Event e : events) {
            sleepUntil(context, e.time());
            context.send(crossing.sensors(e.track()), e.input());
            last = e.time();
        }
        sleepUntil(context, last + QUIET / speed);
        crossing.stop();

        return context.trace().stream().map(l -> {
            Entry e = l.entry();
            if (e instanceof Entry.BarOut(BarrierOut.StartTimer(long ms))) {
                e = new Entry.BarOut(new BarrierOut.StartTimer(ms * speed));
            }
            return new Logged(l.time() * speed, e);
        }).toList();
    }

    private static void sleepUntil(RunContext context, long ms) {
        long left = ms - context.now();
        if (left > 0) {
            try {
                Thread.sleep(left);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
