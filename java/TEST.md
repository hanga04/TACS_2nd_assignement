# Railway level crossing with two tracks: test plan

How the specification in [SPEC.md](SPEC.md) is verified: what is tested, when
it is enough, and how the tests are built. Each test is a scenario, run on the
real threads: a text file saying what the trains do and what goes wrong, and
an expected log, written from the specification.

## 1. Criteria

The tests are adequate when:

1. **Coverage.** The scenarios exercise every journey (J1 to J3), every flow
   (A1, A2, E1, E2) and every transition (T1 to T12), as section 2 shows; every
   state is reached (`Fault` by S4 and S5).
2. **Requirements verification.** Every property (P1 to P4) is challenged by at
   least one scenario, and the actual logs match the expected logs, time bounds
   included. The expected logs are written from the specification, never from
   the program's output. P2 is also checked over every whole log, since a gap
   (`...`) in an expected log could hide a violation.
3. **Design conformance.** Each decision function (`onInput`) is reviewed
   against its state machine (SPEC.md, section 3.3): every transition, with
   its guard, actions and next state, and every other message ignored.
4. **Concurrency.** S7, where two requests race, runs 10 times; every run must
   match its expected log, which allows every valid order.

**Limitations.** Passing the tests is evidence, not proof for every
interleaving of the threads. The only fault simulated is stuck barriers.

## 2. Test scenarios

Unless a scenario says otherwise, a train passes the exit sensor
`THROUGH` = 11 s after the approach sensor (it reaches the crossing at 8 s),
and the barriers move in `TRAVEL` = 4 s.

| # | Scenario | What happens | Inputs | Expected log | New transitions |
|---|---|---|---|---|---|
| S1 | Main scenario (J1; P1, P2, P4) | A train on A: the barriers are down at 4 s, the train leaves at 11 s, the road reopens at 15 s. | train 1 at 0 on A | all of it, as in the sequence diagram of SPEC.md, section 3.2 | T1, T2, T3, T5, T8, T9 |
| S2 | A second train while the road is closed (J2; P2, P4) | A train on A; a train on B approaches at 6 s. A leaves at 11 s, but the barriers stay down until B leaves at 17 s. | train 1 at 0 on A; train 2 at 6 000 on B | all of it | T6, T7 |
| S3 | A train while the barriers rise (A1; P1, P2, P4) | The barriers start rising at 11 s after A; a train on B approaches at 13 s, so they go down again at once. | train 1 at 0 on A; train 2 at 13 000 on B | the end, from A's exit | T10 |
| S4 | Barriers stuck while lowering (E1; P3) | A train on A; the barriers never confirm they are lowered: the alarm sounds 6 s later. | train 1 at 0 on A; 1st movement stuck | all of it: after the alarm, only A's own messages | T11 |
| S5 | Barriers stuck while rising (E2; P3, P4) | As S1, but the barriers never confirm they are raised: the alarm sounds, and the lights stay on. | train 1 at 0 on A; 2nd movement stuck | the end, from A's exit | T12 |
| S6 | A train while the barriers lower (A2; P1, P2, P4) | A train on A; a train on B approaches at 2 s, while the barriers are lowering. The road reopens only after B leaves at 13 s. | train 1 at 0 on A; train 2 at 2 000 on B | all of it | T4 |
| S7 | Two trains at the same time (J3; P2) | Trains on A and B approach at the same instant, so their requests race to the barrier controller. The barriers move once each way. | train 1 at 0 on A; train 2 at 0 on B; run 10 times | with gaps where the second track's lines may come | none |
| S9 | A train after the alarm (E2; P3, D7) | As S5, the barriers stick while rising after A leaves, and the alarm sounds at 17 s; a train on B approaches at 19 s. The controller stays in `Fault`: B's request changes nothing, and the lights keep flashing. | train 1 at 0 on A; train 2 at 19 000 on B; 2nd movement stuck | all of it: after the alarm, only the tracks' messages, and never `Lights(Off)` | none: `Fault` ignores `Request` (D6, D7) |

Together, S1 to S6 take all twelve transitions; S7 adds the race; S9 checks
that a train after the alarm changes nothing.

| Property | Scenarios | How it is checked |
|---|---|---|
| P1 | S1, S3, S6 | `BarIn(Lowered)  within 6000 of` the approach |
| P2 | all | the whole-log check `raisedWithTrainNear`; in S2 and S6 the expected log shows that the first exit raises nothing |
| P3 | S4, S5 | `BarIn(Timeout)  after 6000 of` and `within 6000 of` the `StartTimer` |
| P4 | S1, S2, S3, S6 | `BarOut(Lights(Off))  within 6000 of` the last exit; in S5, no `Lights(Off)` |

## 3. Test implementation

### 3.1 Test architecture

The tests drive the system from outside, as the trains would, and judge it
only by its log. One test runs every scenario file through the test driver,
checks P2 over the log, and has the provided tool,
[`tracecheck`](tracecheck/README.md), compare it with the expected log.

| Part | Where | Responsibility |
|---|---|---|
| The scenarios | `scenarios/` | a scenario file and an expected log for each scenario (section 3.3) |
| The test | `java/src/test/java/crossing/LevelCrossingTest.java` | `everyScenarioFile` runs every scenario file (S7 ten times), checks P2 over the whole log, writes the actual log to `java/target/scenarios/`, and runs tracecheck on it; `p2CheckCatchesAViolation` checks the P2 check itself |
| The test driver | `java/src/test/java/crossing/ScenarioRunner.java` | reads a scenario file; `run(scenario, speed)` starts the crossing with its times divided by `speed`, plays the trains on the test's thread, stops the crossing, and returns the log in the crossing's time |
| The checker | `tracecheck/tracecheck.py` | compares an actual log with its expected log (provided with the assignment) |
| One command | `mvn test`, in `java/` | compiles with every warning as an error, and runs every test |

### 3.2 The fake environment

The test driver plays the trains. At the train's time it puts `Approach` in
its track controller's inbox, and `through` later it puts `Exit`. The fake
barrier hardware (part of the system, SPEC.md D3) confirms each movement
`TRAVEL` after the latest motor command, unless the scenario makes it stuck.

A run ends `QUIET` = 14 s after the last train event: long enough for the
barriers to rise or to time out. The test driver then stops every thread and
returns the log.

### 3.3 Scenario files and expected logs

A scenario file (`scenarios/<name>.txt`) says what happens. Text after `#` is
a comment.

```text
through = 11000        # a train passes the exit sensor 11000 ms after the approach sensor (default THROUGH)
travel = 4000          # the barriers take 4000 ms to move (default TRAVEL)
stuck = 2              # the barriers' 2nd movement (lowerings and raisings counted together) is never confirmed
train 1 at 0 on a      # train 1 passes track A's approach sensor at 0 ms
```

Its expected log (`scenarios/<name>.expected.txt`) has one line per logged
message (SPEC.md, Table 4), in order. `...` stands for any number of lines;
without a final `...`, nothing may follow the last line. A label (`t1:`)
names a line, and a later line may bound its time from it: `within 6000 of t1`
(at most, plus `SLACK`) or `after 6000 of t1` (at least), with the property and
the named time in a comment. To write one, follow the scenario through the
state machines: each message a controller receives is followed by the actions
of the transition it triggers, in the order the state machine lists them. The
full notation is in [tracecheck/README.md](tracecheck/README.md).

### 3.4 Testing on real threads

Everything runs on real threads, `SPEED` = 10 times faster than real time: the
test driver divides every time by 10, and multiplies the times in the log back.
Threads are late by a few milliseconds, sometimes more. So:

- Scenarios keep independent events at least 2 s apart.
- Where events happen together (S7), the expected log allows every order: the
  two track controllers and the barrier controller run on their own threads,
  so the second track's lines may come before, between or after the barrier
  controller's first lines, and the expected log has a gap at each place.

| Name | Value | Meaning |
|---|---|---|
| `TRAVEL` | 4 000 ms | fake hardware: time the barriers take to move |
| `THROUGH` | 11 000 ms | default time from a train's approach sensor to its exit sensor |
| `QUIET` | 14 000 ms | a run ends this long after the last train event |
| `SLACK` | 500 ms | how late a bounded line may be (tracecheck's default: 50 ms of real time) |
| `SPEED` | 10 | the tests run 10 times faster than real time |
