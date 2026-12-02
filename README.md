# Railway level crossing with two tracks

TACS 2026/27 (FEUP), Assignment II: Agentic MDE for Embedded Controllers,
problem 8. A controller for a level crossing where a road crosses two railway
tracks, built from behavioural models (state machines, sequence diagrams and
temporal properties) by AI agents, and checked by timed scenario tests.

Each track has a controller that reads its approach and exit sensors; both
share the road barriers, owned by a barrier controller that lowers them when a
train comes and raises them only when no train is near. Each component runs on
its own thread, and they exchange messages over bounded queues. The barriers
are faked by a thread, and the tests play the trains.

The project started from the teachers' worked example, the two-door airlock
in Java (MIT licence, see `LICENSE`): the same layout, run context, test
architecture and checker, adapted to this problem (see the agent log).

| | |
|---|---|
| Specification: context, requirements (journeys, properties with their hazards, times), design (UML views, design decisions, modules) | [SPEC.md](java/SPEC.md) |
| Test plan: criteria, test scenarios, how the tests are built | [TEST.md](java/TEST.md) |
| Scenario files and expected logs (S1 to S7) | [scenarios/](scenarios/) |
| tracecheck: compares actual logs with expected logs (provided; Python, standard library only) | [tracecheck/](tracecheck/README.md) |
| Agent context: general rules | [AGENTS.md](java/AGENTS.md) |
| Agent skills: add a scenario, derive an expected log, review a state machine | [.github/skills/](.github/skills/) |
| Java version: code, tests, agent context, agent log | [java/](java/README.md) |

## Run it

Java 21 and Maven; the tests run the checker, so they also need Python 3.8 or
later (as `python3`, or `python` on Windows, or set `PYTHON`).

```
cd java
mvn test          # every check, about 45 s; each scenario's log goes to java/target/scenarios/
```

GitHub runs the same command on every push and pull request
(`.github/workflows/test.yml`).

## How it works

- **Each component is an active object:** its own thread, its own bounded
  inbox, and a decision function (`onInput`) that only decides.
- **Every message is logged** with its time, in the format of the expected
  logs.
- **The tests run the real threads,** 10 times faster than real time, and
  compare each run's log with its expected log, written from the
  specification.

## What this version leaves out

To keep the model small: railway signals, obstacle detection on the road, and
a reset after an alarm (SPEC.md, section 2.4). The only fault simulated is
stuck barriers.

## License

MIT (see `LICENSE`), as the worked example it started from.
