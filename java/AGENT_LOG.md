# Agent log

This is a copied skeleton of the already implemented agent log for "airlock" repository.

| # | Tool and model | Goal | Context given | Prompt summary | Accepted | What was wrong, and how it was detected |
|---|---|---|---|---|---|---|
| 1 | Bianca | Claude (claude.ai), Opus 5.5 | none | Design (SPEC.md, section 3) and the main code, adapted from the airlock's classes, renamed with `git mv`: `Messages`, `RunContext`, `TrackController` (was `Interlocker`), `BarrierController` (was `DoorController`), `BarrierHardware` (was `DoorHardware`), `LevelCrossing` (was `Airlock`); the skill `review-state-machine` | SPEC.md sections 1 and 2, `java/AGENTS.md`, the airlock's Java code | "generate the most simple version possible", then "update the solution to match the skeleton" | yes, with the corrections in the last column | The agent named the system class `Crossing`, while `java/AGENTS.md` names it `LevelCrossing`: found by comparing the code with the agent rules, and renamed. The agent's design section had figure captions and a module diagram; reduced to text, keeping as Mermaid only the diagrams the brief requires (communication diagram, state machines, sequence diagram of S1). |


## Code review checklist

- [ ] Each `onInput` matches its state machine in SPEC.md 3.3, transition by transition, and ignores every other message
- [ ] The barriers rise only on the last release (`near` back to 0), and lower again on a request while rising
- [ ] Every timer is stopped or replaced when its state is left; a late `Lowered`, `Raised` or `Timeout` is ignored
- [ ] No exception swallowed; `InterruptedException` restores the interrupt flag
- [ ] No unbounded queues, and no shared state between components
- [ ] Each thread stops when `stopped()` is true, and `send` cannot block for ever
- [ ] The change cites the ids it serves, and the tags are on the right code

