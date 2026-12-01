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

