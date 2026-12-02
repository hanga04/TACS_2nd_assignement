package crossing;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import crossing.Messages.BarrierOut;
import crossing.Messages.Entry;
import crossing.Messages.Motion;
import crossing.Messages.Track;
import crossing.Messages.TrackIn;
import crossing.RunContext.Logged;
import crossing.ScenarioRunner.Scenario;

/**
 * The system test: every scenario file in ../scenarios/, on real threads, 10
 * times faster than real time. P2 is checked over the whole log; then the log
 * is written to target/scenarios/name.actual.txt and compared with the
 * expected log by the provided tool, tracecheck (Python 3.8 or later:
 * python3, python on Windows, or the program named by PYTHON).
 */
class LevelCrossingTest {
    private static final long SPEED = 10;
    private static final Path SCENARIOS = Path.of("../scenarios");
    private static final Path TRACECHECK = Path.of("../tracecheck/tracecheck.py");
    private static final Path ACTUAL_DIR = Path.of("target/scenarios");
    /** The race scenario, run RACE_RUNS times (TEST.md, criterion 4). */
    private static final String RACE = "s7_simultaneous";
    private static final int RACE_RUNS = 10;

    /**
     * P2 over the whole log: the barriers never start rising while a track has
     * a train near (an Approach and not yet its Exit). Returns why it is
     * broken, or null.
     */
    // Verifies: P2
    static String raisedWithTrainNear(List<Logged> log) {
        Set<Track> near = new HashSet<>();
        for (Logged l : log) {
            if (l.entry() instanceof Entry.In(Track track, TrackIn input)) {
                if (input == TrackIn.Approach) {
                    near.add(track);
                } else {
                    near.remove(track);
                }
            } else if (l.entry() instanceof Entry.BarOut(BarrierOut.Motor(Motion motion))
                    && motion == Motion.Raise && !near.isEmpty()) {
                return "P2 broken at " + l.time() + " ms: Motor(Raise) while a train is near on " + near;
            }
        }
        return null;
    }

    /** Writes the actual log, one line per message, with its time as a comment. */
    private static Path writeActual(String name, List<Logged> log) throws IOException {
        StringBuilder text = new StringBuilder("# Actual log of " + name + ", in the crossing's time.\n");
        for (Logged l : log) {
            text.append(String.format("%-28s# %d ms%n", l.entry(), l.time()));
        }
        Files.createDirectories(ACTUAL_DIR);
        Path path = ACTUAL_DIR.resolve(name + ".actual.txt");
        Files.writeString(path, text, StandardCharsets.UTF_8);
        return path;
    }

    /** Runs tracecheck; returns null if the actual log matches the expected log, or tracecheck's report. */
    private static String tracecheck(Path expected, Path actual) throws IOException, InterruptedException {
        String python = System.getenv().getOrDefault("PYTHON",
                System.getProperty("os.name").startsWith("Windows") ? "python" : "python3");
        Process p = new ProcessBuilder(python, "-I", TRACECHECK.toString(), expected.toString(), actual.toString())
                .redirectErrorStream(true).start();
        String report = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return p.waitFor() == 0 ? null : report;
    }

    // Scenario: S1, S2, S3, S4, S5, S6, S7
    // Verifies: P1, P2, P3, P4
    @Test
    void everyScenarioFile() throws IOException, InterruptedException {
        List<String> names;
        try (Stream<Path> files = Files.list(SCENARIOS)) {
            names = files.map(p -> p.getFileName().toString())
                    .filter(f -> f.endsWith(".txt") && !f.endsWith(".expected.txt"))
                    .map(f -> f.substring(0, f.length() - ".txt".length()))
                    .sorted()
                    .toList();
        }
        List<String> failures = new ArrayList<>();
        for (String name : names) {
            Scenario scenario = Scenario.parse(Files.readString(SCENARIOS.resolve(name + ".txt"), StandardCharsets.UTF_8));
            int runs = name.equals(RACE) ? RACE_RUNS : 1;
            for (int run = 1; run <= runs; run++) {
                List<Logged> log = ScenarioRunner.run(scenario, SPEED);
                Path actual = writeActual(name, log);
                String why = raisedWithTrainNear(log);
                if (why == null) {
                    why = tracecheck(SCENARIOS.resolve(name + ".expected.txt"), actual);
                }
                if (why != null) {
                    failures.add(name + ", run " + run + " of " + runs + " (log in java/" + actual + "):\n" + why);
                    break;
                }
            }
            System.out.println(name + ": " + runs + (runs == 1 ? " run" : " runs"));
        }
        assertTrue(failures.isEmpty(), String.join("\n\n", failures));
    }

    /** The whole-log check itself must catch a log that breaks P2. */
    // Verifies: P2
    @Test
    void p2CheckCatchesAViolation() {
        List<Logged> log = List.of(
                new Logged(0, new Entry.In(Track.A, TrackIn.Approach)),
                new Logged(5_000, new Entry.BarOut(new BarrierOut.Motor(Motion.Raise))));
        assertNotNull(raisedWithTrainNear(log));
    }
}
