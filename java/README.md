# Level crossing in Java

The Java version of the level crossing. The specification, the test plan and
the scenarios are one level up: start with [../README.md](../README.md).

## Run it

Java 21 or later, and Maven. The tests run the provided checker,
`../tracecheck/tracecheck.py`: they need Python 3.8 or later, as `python3`
(`python` on Windows; or set `PYTHON`).

```
mvn test          # every check (about 45 s: the tests run on real threads);
                  # each scenario's actual log goes to target/scenarios/
```

The compiler treats every warning as an error (`-Xlint:all -Werror` in
`pom.xml`): that is this version's linter.

## Where things are

What each module does and exposes, and what it shares between threads:
[SPEC.md, section 3.4](SPEC.md); the test architecture:
[TEST.md, section 3.1](TEST.md).

| Part | File (in `src/main/java/crossing/` or `src/test/java/crossing/`) |
|---|---|
| Messages, log entries | [Messages.java](src/main/java/crossing/Messages.java) |
| Components: decisions (`onInput`) and threads (`run`) | [TrackController.java](src/main/java/crossing/TrackController.java), [BarrierController.java](src/main/java/crossing/BarrierController.java) |
| The system: starts and stops the four threads (the communication diagram in code) | [LevelCrossing.java](src/main/java/crossing/LevelCrossing.java) |
| Fake barrier hardware, stuck movements | [BarrierHardware.java](src/main/java/crossing/BarrierHardware.java) |
| Run context: clock, event log, stop flag; queue helpers | [RunContext.java](src/main/java/crossing/RunContext.java) |
| The test driver: scenarios (trains, stuck movement), their file format, and running them | [ScenarioRunner.java](src/test/java/crossing/ScenarioRunner.java) |
| System test: every scenario file against its expected log, and P2 over every log | [LevelCrossingTest.java](src/test/java/crossing/LevelCrossingTest.java) |
| Agent context (Java part), agent log and code review checklist | [AGENTS.md](AGENTS.md), [AGENT_LOG.md](AGENT_LOG.md) |

Queues are bounded (`ArrayBlockingQueue`), and the only library is JUnit.
