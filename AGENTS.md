# Project rules for AI agents

These rules hold for any language. `java/AGENTS.md` adds the architecture and
the forbidden constructs of the Java version.

Read `SPEC.md` first, then `TEST.md`. They are the reference: if the code and
the specification disagree, stop and say so, and do not change a property to
make a test pass.

## Architecture, in any language

- One component per active object (track controller, barrier controller): a
  decision function that only decides (no I/O, threads or clock), and a thread
  that does what was decided (SPEC.md, D4).
- The barriers are owned by the barrier controller; the tracks only send
  `Request` and `Release` (D2).
- One function starts the system, the fake hardware included: it creates the
  queues and starts the threads, and is given the controller's times (D9) and
  the fake hardware's settings. Components get their queues there, never from
  each other. It knows nothing of the scenario.
- The controller uses only the real clock. Running faster than real time is
  the test driver's job: it gives shorter times, speeds up the environment the
  same way, and converts the log back.
- The environment is the trains: the test driver puts the sensors' events in
  the track controllers' inboxes. The barrier hardware is a fake driver, one
  thread, inside the system (D3).
- Only the queues and the run context (the clock, the event log and the stop
  flag) are shared; SPEC.md, section 3.4, says how each is protected. Every
  message is logged, in the format of the expected logs.
- `scenarios/`: scenario files and expected logs (`*.expected.txt`). One test
  runs every file there: to add a scenario, add its file and its expected log.
- The expected logs are written by the students. Propose changes, but do not
  edit them unless asked.

## Conventions

- One small task at a time. Run every test before reporting a task as
  finished, and report any failure as it is.
- Every timing value is a named constant that matches `SPEC.md` (required
  times: `BARRIER_TIMEOUT`, `DOWN_LIMIT`, `REOPEN_LIMIT`) or `TEST.md` (test
  values: `TRAVEL`, `THROUGH`, `QUIET`, `SLACK`, `SPEED`).
- Test first: each task starts from a scenario that fails (its file and
  expected log, from the specification). Implement just enough for it to
  pass, then refactor with every scenario passing. Never edit an expected log
  to make a test pass.
- Every failure found by a test becomes a regression test.
- A time bound in an expected log (`after 6000 of t1`, `within 6000 of t1`)
  is a required time of `SPEC.md`, named in a comment (`# P3: BARRIER_TIMEOUT`).
- An expected log is written from the specification (the main scenario's
  sequence diagram, or the scenario's description in `TEST.md`), never from
  the program's output. If a test shows they differ, stop and say so: either
  the code or the specification is wrong.
- Tests on threads keep wide margins: no scenario may depend on the order of
  two events less than 2 s apart (in the crossing's time); where events happen
  together, the expected log allows every order.
- Traceability: every item in `SPEC.md` and `TEST.md` has an id (J1 journeys,
  A1 and E1 flows, P1 properties, T1 transitions, D1 design decisions, S1
  scenarios). Code that provides one carries `// Implements: P1`, and a test
  that checks one carries `// Verifies: P1`. Say which ids each change serves.

## Forbidden, in any language

- shared state between components other than the clock, the log and the stop
  flag (send a message instead)
- unbounded queues
- sleeping or reading the clock in a decision function
- any library beyond the standard one and the test framework, without approval
