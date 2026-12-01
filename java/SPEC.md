# Railway level crossing with two tracks: specification

This document specifies the context, requirements and design of the
controller of a railway level crossing with two tracks.

## 1. Context

A road crosses two railway tracks, A and B, at a level crossing.
Trains on either track may come at any time, alone or together.

Each **track** has two sensors:
- an **approach sensor**, far enough before the crossing, which reports that a
  train is coming;
- an **exit sensor** after the crossing, which reports that the train has
  completely left it.

The **road** has:
- two **barriers**, one on each side, moved together by one motor command and
  confirmed by one pair of sensors, *lowered* and *raised*;
- **flashing lights**, on whenever the road is closed or closing;
- a **siren**, which sounds the alarm when the barriers get stuck.


## 2. Requirements

### 2.1 Functional requirements

What the controller must do, as journeys (the normal cases) and as
alternative and exception flows.

#### Table 1. Journeys

| # | Journey |
|---|---|
| J1 | A train passes on one track: the controller closes the road (lights flashing, barriers lowered) before the train reaches it, and reopens it once the train has left. |
| J2 | A second train comes on the other track while the road is closed for the first: the barriers stay down until both trains have left. |
| J3 | Trains come on both tracks at the same moment: the road closes once, and reopens after both have left. |

#### Table 2. Alternative and exception flows

| # | Flow | What the controller does |
|---|---|---|
| A1 | A train comes while the barriers are rising after another train. | The barriers go down again at once. |
| A2 | A train comes on the other track while the barriers are still lowering. | Nothing changes for the barriers; they rise only after both trains have left. |
| E1 | The barriers get stuck while lowering. | The controller sounds the alarm and keeps the lights flashing. |
| E2 | The barriers get stuck while rising. | The controller sounds the alarm and keeps the lights flashing: the road is not reported open. |


### 2.2 Non-functional requirements: temporal properties

What must always hold, and within which times.

#### Table 3. Temporal properties

| # | Kind | Property | Hazard if violated |
|---|---|---|---|
| P1 | bounded response | After a track reports an approach, the barriers are confirmed lowered within `DOWN_LIMIT` = 6 s, unless an alarm comes first. Since a train needs at least `REACH` = 8 s from the approach sensor to the crossing (section 2.4), the barriers are down before it arrives. | a train crosses an open road (severe) |
| P2 | safety | The barriers start rising only when no train is near: never while a track has reported an approach and not yet its exit. | the road reopens with a train about to cross (severe) |
| P3 | robustness | Assuming working barriers move in about `TRAVEL` = 4 s, a movement not confirmed within `BARRIER_TIMEOUT` = 6 s sounds the alarm at that moment, and only then; after the alarm the lights keep flashing. | stuck barriers go unnoticed, or false alarms (severe) |
| P4 | bounded response | When the last train near the crossing reports its exit, the barriers start rising at once, and the road reopens (lights off) within `REOPEN_LIMIT` = 6 s, unless a train approaches or an alarm comes first. | the road stays closed with no train near (low) |

All are *temporal properties*. P2 is a *safety property*: nothing bad ever
happens. P1 and P4 are *bounded response* properties: something good happens
within a time limit. P3 is both. The times are scaled down to keep the tests
short.

### 2.3 Main journey, as the road user sees it

1. A train on track A passes the approach sensor.
2. The crossing starts the lights flashing and lowers the barriers.
3. The barriers are confirmed lowered, within `DOWN_LIMIT` = 6 s (P1).
4. The train reaches the crossing, at least `REACH` = 8 s after the sensor.
5. The train passes the exit sensor.
6. The crossing raises the barriers.
7. The barriers are confirmed raised, within `REOPEN_LIMIT` = 6 s (P4).
8. The crossing turns the lights off: the road is open.

### 2.4 Constraints, assumptions and exclusions

Constraints, on the solution:

- Each component runs on its own thread, and they share nothing but bounded
  message queues and the run context: the event log, the clock and the stop flag.
- The barrier hardware is faked by a thread; the sensors' events are put in
  the track controllers' queues by the test driver, which plays the trains.
- Java 21 and Maven, with JUnit 5 as the only library; the provided checker,
  tracecheck, needs Python 3.8 or later.

Assumptions, on the environment:

- A train needs at least `REACH` = 8 s from the approach sensor to the
  crossing, more than `DOWN_LIMIT` (P1).
- One train at a time per track: a train reports its exit before the next
  train on the same track reports its approach.
- Each sensor reports each train exactly once.
- The two barriers move together and are confirmed together.

Exclusions (left out to keep the model small):

- Railway signals: trains are not stopped when the barriers fail; a real
  crossing would also hold trains at a signal (E1).
- Road vehicles or obstacles on the crossing are not detected.
- Resetting the controller after an alarm.


## 3. Design

### 3.1 Structure

Four active objects, each with its own thread and one bounded inbox. The
communication diagram shows them at runtime, with the messages on each link;
the test driver is the environment, and plays the trains.

```mermaid
flowchart TB
    driver((test driver: the trains))
    trkA["track A controller : TrackController"]
    trkB["track B controller : TrackController"]
    bar["barrier controller : BarrierController"]
    hw["barrier hardware : BarrierHardware (fake)"]
    driver ---|"Approach, Exit ↓"| trkA
    driver ---|"Approach, Exit ↓"| trkB
    trkA ---|"Request, Release ↓"| bar
    trkB ---|"Request, Release ↓"| bar
    bar ---|"Motor, Lights, Alarm ↓<br/>↑ Lowered, Raised"| hw
```

The **shared resource is the barriers**, owned by the barrier controller (D2).
A track controller sends **Request** when its train approaches, and
**Release** when its train has left. The barrier controller counts the trains
near the crossing (`near`): it lowers the barriers on the first request, and
raises them only when the count is back to zero. This is what makes P2 hold.

#### Table 4. Messages

Each controller logs every message it receives from the sensors, the hardware
or its timer, and every message it sends. `Request` and `Release` are logged
once, by the track that sends them.

| Message | From → to | Meaning | In the log |
|---|---|---|---|
| `Approach`, `Exit` | sensor (test driver) → track controller | a train passes the approach sensor; the exit sensor | `In(A, Approach)`, `In(A, Exit)` |
| `Request`, `Release` | track controller → barrier controller | a train is coming on this track; it has left | `Out(A, Request)`, `Out(A, Release)` |
| `Motor(Lower)`, `Motor(Raise)` | barrier controller → barrier hardware | start moving the barriers; a new command replaces the movement under way | `BarOut(Motor(Lower))` |
| `Lights(Flashing)`, `Lights(Off)` | barrier controller → barrier hardware | set the road lights | `BarOut(Lights(Flashing))` |
| `Alarm` | barrier controller → barrier hardware | sound the siren | `BarOut(Alarm)` |
| `Lowered`, `Raised` | barrier hardware → barrier controller | the sensors confirm the movement | `BarIn(Lowered)`, `BarIn(Raised)` |
| `StartTimer(ms)`, `StopTimer` | barrier controller → itself | set its timer to `ms` from now, replacing any running one; stop it | `BarOut(StartTimer(6000))`, `BarOut(StopTimer)` |
| `Timeout` | the timer → barrier controller | the timer has run out | `BarIn(Timeout)` |

### 3.2 Main scenario with internal interactions (S1)

One train on track A. It reaches the crossing at 8 000 ms, when the barriers
are already down. The expected log of S1 is copied from this sequence diagram.

```mermaid
sequenceDiagram
    participant D as test driver (train on A)
    participant A as track A controller
    participant C as barrier controller
    participant H as barrier hardware
    Note left of D: t = 0 ms
    D->>A: Approach
    A->>C: Request
    C->>H: Lights(Flashing)
    C->>H: Motor(Lower)
    C->>C: StartTimer(BARRIER_TIMEOUT)
    Note left of D: t = 4 000 ms
    H->>C: Lowered
    C->>C: StopTimer
    Note left of D: t = 11 000 ms
    D->>A: Exit
    A->>C: Release
    C->>H: Motor(Raise)
    C->>C: StartTimer(BARRIER_TIMEOUT)
    Note left of D: t = 15 000 ms
    H->>C: Raised
    C->>C: StopTimer
    C->>H: Lights(Off)
```

### 3.3 State machines

Each component decides with a state machine, coded as a decision function,
`onInput`: given a message, it changes the state and returns the actions,
with no I/O, threads or clock (D4).

**M1: Track controller** (one per track)

```mermaid
stateDiagram-v2
    direction LR
    [*] --> Idle
    Idle --> Near: T1 Approach / Request
    Near --> Idle: T2 Exit / Release
```

Ignored (D6): `Approach` in `Near`, `Exit` in `Idle`.

**M2: Barrier controller**

`near` counts the trains near the crossing (0 in `Up` and `Raising`). A
release goes through a choice. The lights are flashing in every state except
`Up`. `Fault` is latched (D7).

```mermaid
stateDiagram-v2
    state last <<choice>>
    [*] --> Up
    Up --> Lowering: T3 Request / near = 1, Lights(Flashing), Motor(Lower), StartTimer(BARRIER_TIMEOUT)
    Lowering --> Lowering: T4 Request / near = near + 1
    Lowering --> Down: T5 Lowered / StopTimer
    Down --> Down: T6 Request / near = near + 1
    Down --> last: Release / near = near - 1
    last --> Down: T7 [near > 0]
    last --> Raising: T8 [near = 0] / Motor(Raise), StartTimer(BARRIER_TIMEOUT)
    Raising --> Up: T9 Raised / StopTimer, Lights(Off)
    Raising --> Lowering: T10 Request / near = 1, Motor(Lower), StartTimer(BARRIER_TIMEOUT)
    Lowering --> Fault: T11 Timeout / Alarm
    Raising --> Fault: T12 Timeout / Alarm
```

Ignored (D6): `Release` in any state but `Down` (by the assumptions it cannot
happen); `Lowered` outside `Lowering` and `Raised` outside `Raising`; `Timeout`
in `Up` or `Down`; every message in `Fault`.

### 3.4 Implementation modules and dependencies

Java package `crossing`, in `java/src/main/java/crossing/`; the tests in
`java/src/test/java/crossing/`.

Dependencies: `LevelCrossing` uses `TrackController`, `BarrierController` and
`BarrierHardware`; these three use `RunContext` and `Messages`. Nothing else
depends on anything.

The only data shared between threads is in `RunContext`: the clock (`start`,
final, only read), the event log (every access `synchronized` on the list),
and the stop flag (an `AtomicBoolean`). The queues are `ArrayBlockingQueue`s
of capacity 16, created by `LevelCrossing.start`.

#### Table 5. Implementation modules

| Module | Responsibility | Exposes |
|---|---|---|
| `Messages.java` | every message of Table 4 and every log entry, as enums, sealed interfaces and records; `toString` is the log format; no behaviour | the message types |
| `RunContext.java` | what the threads of one run share: the clock, the event log and the stop flag; bounded queues | `log`, `send`, `receive`, `stop`, `trace` |
| `TrackController.java` | M1: the decision function and the thread | `onInput`, `run` |
| `BarrierController.java` | M2: the times (`BARRIER_TIMEOUT`, `DOWN_LIMIT`, `REOPEN_LIMIT`), the decision function, and the thread, which keeps the timer as a deadline (D5) | `onInput`, `run` |
| `BarrierHardware.java` | the fake barriers: confirms a movement `TRAVEL` after the latest motor command, unless the scenario makes it stuck | `TRAVEL`, `Config`, `run` |
| `LevelCrossing.java` | creates the four queues and starts the four threads; stops them; knows nothing of the scenario | `start`, `sensors`, `stop` |

### 3.5 Summary of design decisions

#### Table 6. Summary of design decisions and their rationale

| # | Decision | Rationale | Serves |
|---|---|---|---|
| D1 | Active objects: two track controllers, a barrier controller and the fake barrier hardware, each with its own thread and one bounded inbox; they share no memory. | no data races; each component can be reviewed alone | all |
| D2 | The barriers are owned by the barrier controller, which counts the trains near the crossing and raises the barriers only when the count is zero. | one owner for the shared resource; two trains make the barriers move once | P2 |
| D3 | The barrier hardware is a component of the system, faked by a thread; the test driver plays the trains and puts the sensors' events in the track controllers' inboxes. | a real driver would replace the fake with no other change | all |
| D4 | Each component decides in a function with no I/O (`onInput`); its thread (`run`) does what was decided. | the code can be reviewed against the state machines line by line | all |
| D5 | The barrier controller keeps one timer, a deadline checked by its own thread; starting a timer replaces the previous one. | no timer thread, and no late timeout from an old timer | P3 |
| D6 | Messages with no transition are ignored. | late confirmations and repeated events are harmless | P2, P3 |
| D7 | `Fault` is latched: the lights keep flashing and nothing else happens. | fail-safe: the road stays closed while the barriers are in doubt | P3 |
| D8 | Every message is logged with its time. | the tests check the whole system, the protocol included | all |
| D9 | The times are parameters given when the system starts; the controller uses only the real clock. | the tests run 10 times faster by giving shorter times | P1, P3, P4 |


