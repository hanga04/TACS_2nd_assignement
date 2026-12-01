# Project rules for AI agents: Java version

Read `../AGENTS.md` first: the rules for any language. This file adds the
Java ones.

## Architecture

Package `crossing`, Java 21, Maven.

- `TrackController.java` and `BarrierController.java`: one component each,
  with one track controller per track (A and B). `onInput` only decides; `run`
  is the component's thread and does what was decided. The track controllers
  turn the sensors' events into requests to close or open the road; the
  barrier controller drives the barriers, the lights and the siren.
- `Messages.java`: every message and log entry, as enums, sealed interfaces
  and records, named as in `SPEC.md`; their `toString` is the format of the
  expected logs. Handle messages with `switch` pattern matching, with no
  `default`, so that the compiler checks that every case is handled.
- `LevelCrossing.java`: the system. `LevelCrossing.start` creates the queues
  and starts the threads of the two track controllers, the barrier controller
  and the barrier hardware; `stop` ends them. It knows nothing of the scenario.
- `BarrierHardware.java`: fake hardware of the barriers, one thread for both
  (they move together). Part of the system, in place of a real driver.
- `RunContext.java`: clock, event log (`synchronized`) and stop flag (atomic).
  Nothing else is shared.
- `src/test/java/crossing/LevelCrossingTest.java`: the system test, which runs
  every scenario file, checks P2 over the whole log, and has
  `../tracecheck/tracecheck.py` compare the actual log with the expected log.
  Do not reimplement that comparison.
- `src/test/java/crossing/ScenarioRunner.java`: the test driver. A `Scenario`
  record (trains, times, fault) and its file format, and `run`, which starts
  the level crossing, plays the trains on the calling thread by putting the
  sensors' events in the track controllers' queues, and stops the level
  crossing. Environment, not system.

## Conventions

- Run `mvn test` before reporting a task as finished. The build must have no
  compiler warnings (`-Xlint:all -Werror`).
- The test `everyScenarioFile` runs every file in `../scenarios/`.

## Forbidden

- unbounded queues (use `ArrayBlockingQueue`, not `LinkedBlockingQueue` without
  a capacity)
- `synchronized`, locks or `volatile` in the components: they share nothing
- catching an exception and ignoring it, except `InterruptedException` while
  shutting down, which restores the interrupt flag
- `null` as a message; `Thread.sleep` or the clock in `onInput`
- any library other than JUnit without approval
