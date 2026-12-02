# Agent log

This is a copied skeleton of the already implemented agent log for "airlock" repository.

| # | Tool and model | Goal | Context given | Prompt summary | Accepted | What was wrong, and how it was detected |
|---|---|---|---|---|---|---|
| 1 | Bianca | Claude (claude.ai), Opus 5.5 | none | Design (SPEC.md, section 3) and the main code, adapted from the airlock's classes, renamed with `git mv`: `Messages`, `RunContext`, `TrackController` (was `Interlocker`), `BarrierController` (was `DoorController`), `BarrierHardware` (was `DoorHardware`), `LevelCrossing` (was `Airlock`); the skill `review-state-machine` | SPEC.md sections 1 and 2, `java/AGENTS.md`, the airlock's Java code | "generate the most simple version possible", then "update the solution to match the skeleton" | yes, with the corrections in the last column | The agent named the system class `Crossing`, while `java/AGENTS.md` names it `LevelCrossing`: found by comparing the code with the agent rules, and renamed. The agent's design section had figure captions and a module diagram; reduced to text, keeping as Mermaid only the diagrams the brief requires (communication diagram, state machines, sequence diagram of S1). |
| 2 | Hanga | Claude (claude.ai), Opus 5.5 | none | Test plan (TEST.md), scenarios S1 to S7 and their expected logs; the skills `add-scenario` and `derive-expected-log` | SPEC.md, the airlock's TEST.md, `tracecheck/README.md` | as entry 1 | yes, with the corrections in the last column | The first S7 expected log allowed the two tracks' lines only before the barrier controller's: S7 failed on run 3 of 10, where track A's `Approach` came between `Motor(Lower)` and `StartTimer`. SPEC.md does not fix that order (three threads), so the expected log was wrong, not the code: corrected with a gap at each place. The expected logs were written in the same session as the code, against the brief's rule on independent oracles: found on rereading the brief; they are re-derived in a fresh session with `derive-expected-log`, from SPEC.md and TEST.md only. |
| 3 | Oana | Claude (claude.ai), Opus 5.5 | none | Test driver (`ScenarioRunner`) and system test (`LevelCrossingTest`, was `AirlockTest`), adapted from the airlock's and renamed with `git mv`; README.md, java/README.md; the GitHub check | SPEC.md, TEST.md, `java/AGENTS.md`, the airlock's Java tests | as entry 1 | yes, with the corrections in the last column | The agent named the test class `CrossingTest`, while `java/AGENTS.md` names it `LevelCrossingTest`: found by comparing with the agent rules, and renamed. To prove the tests test something, four bugs were put in one at a time, and each made the test fail: raising on the first release (S2, S6, S7, P2 check), ignoring a request while rising (S3), a 5 s timeout (S1 to S5), not counting a request while lowering (S6). Running mvn test on main showed that the main code did not compile and that S7's expected log was too strict; both reported to the group. |


## Code review checklist

- [ ] Each `onInput` matches its state machine in SPEC.md 3.3, transition by transition, and ignores every other message
- [ ] The barriers rise only on the last release (`near` back to 0), and lower again on a request while rising
- [ ] Every timer is stopped or replaced when its state is left; a late `Lowered`, `Raised` or `Timeout` is ignored
- [ ] No exception swallowed; `InterruptedException` restores the interrupt flag
- [ ] No unbounded queues, and no shared state between components
- [ ] Each thread stops when `stopped()` is true, and `send` cannot block for ever
- [ ] The change cites the ids it serves, and the tags are on the right code

