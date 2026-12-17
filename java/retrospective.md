# Retrospective

Our project was a railway level crossing with two tracks (problem 8). We wrote the spec, built the controller and tested it with help from AI agents, starting from the teachers' airlock example in Java. In the end all seven scenarios pass with `mvn test`, and the race scenario passes ten times in a row.

## What went well

- **Starting from the airlock.** Its structure and tests fit our problem, so we could focus on the models. We renamed its classes instead of deleting them, so git kept their history.
- **A small design.** The controller counts trains near the crossing and raises the barriers when the count is back to zero. That one rule covers safety property P2.
- **Spec first.** Properties P1 to P4 came before the code, and the expected logs were based on them.
- **Real tests.** The tests run real threads and compare each log with an expected one. Four bugs we added on purpose were all caught.

## What didn't go so well

- At first, one agent session wrote both the code and the expected logs, so we had to redo the logs separately.
- The first draft was in Python and too big, so we redid it in Java.
- `main` didn't compile for a while because half of a change was merged before the other half.
- We rotated roles only at the very end.

## The agent's mistakes

| Mistake | How we caught it | What we did |
|---|---|---|
| Wrote it in Python, with extra features | Checked it against our Java skeleton | Redid it in Java |
| Planned to delete the airlock code | Reviewed its plan | Renamed the files with `git mv` instead |
| Wrong class names (`Crossing`, `CrossingTest`) | Compared with `java/AGENTS.md` | Renamed them |
| S7's expected log was too strict | S7 failed on run 3 of 10 | Fixed the log, not the code |
| Expected logs written in the same session as the code | Reread the brief | Rewrote them separately |

## How we worked with the agents

The agent wrote drafts and we made the decisions, reviewing each step before moving on. `AGENTS.md` gave it rules, and the skills in `.github/skills/` kept repeated tasks consistent. Everything is logged in `java/AGENT_LOG.md`.

## What we'd do differently

- Write expected logs before the code, in a separate session.
- Rotate roles earlier.
- Only merge pull requests that build on their own.
- Add the missing parts: signals, obstacle detection, and a reset after an alarm.

## Personal reflections

- **Mara:** I learned to check the agent's first plan carefully, because it can look complete and still be the wrong language or delete things we need.
- **Oana:** Planting bugs on purpose was the best way to see that our tests actually catch something: each of the four bugs I added made a scenario fail. Writing the expected log for S9 also showed me how easily a `...` can hide a mistake, so I listed the whole log.