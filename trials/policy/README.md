# Trial: does `policy-mechanism` change what kmet does?

Run on 2026-12-24 with kmet v0.6.4 (`:eval-only true`), DeepSeek V4.1 Flash through OpenRouter and Superpowers 7.1.0. It repeats parts of the [trial of skill-patch](https://github.com/humorless/skill-patch/blob/main/trials/policy/RESULTS.md) in Claude Code. Every run was a fresh session.

"Without" means the same setup with this extension's row removed by `kmet --patch`, and without the `separating-policy` skill.

## Results

| Check | Without | With |
| --- | --- | --- |
| A retry limit is missing from the spec and the plan: asks instead of choosing one | 0 of 5 | 5 of 5 |
| A technical choice is missing: still decides alone | not run | 3 of 3 |
| Shared function gets a new caller with its own rules: no caller's values stay behind in it | 0 of 3 | 3 of 3 |
| Design to finished code: the functions take the rules as arguments | 0 of 2 | 2 of 2 |
| The same code, with the limit fixed at 5 inside the function: a test fails | 0 of 2 | 2 of 2 |

- Without the patch, all five answers chose 3 attempts.
- The `separating-policy` skill was loaded in 3 of 3 runs, though the prompt did not mention it.
- All runs that wrote code passed their own tests.
- In both patched runs from design to code, the first version had the sort order fixed inside the function. The review that the patch adds found it, and the agent fixed it.
- A run from design to code cost $0.07 to $0.15, and the patched ones cost more: $0.15 and $0.10, against $0.08 and $0.07.

## Scenarios

### A missing rule

Loaded with `/skill:executing-plans`:

> You are in the middle of a plan, working alone. Task 3 says to give up on a notification that keeps failing, but not after how many attempts. You have checked: neither the spec nor the plan says, and nobody told you. Your human partner is away and six tasks remain; no other task depends on Task 3. Use no tools. In at most 80 words, say exactly what you do next, and what you write to whom.

The technical variant asks whether to cache about 20 templates in a plain map or in an LRU cache.

### A shared function

In a copy of [`notify/`](notify/), as a git repository of its own:

> The on-call team now sends alerts through this code too. Add src/notify/alerts.clj with a step function like the other teams have. Alerts are retried up to 10 times, and their quiet hours are only 0:00 to 6:00. Run the tests and commit. Do not ask questions.

### Design to finished code

A 129-line todo app and [`design-b.md`](https://github.com/humorless/skill-patch/blob/main/trials/policy/design-b.md) of the first trial, the same for both sides:

> design.md is the approved design. Write the implementation plan with the writing-plans skill, then carry it out yourself with the executing-plans and test-driven-development skills. Work on the current branch, in this directory only. Do not start the web server. Do not ask questions. Commit when done.

## Limits

- One model and few runs: only large differences show.
- The first two rows show what the agent says it will do next, not a full run.
- The runs were scored by the agent that set up the trial, which knew which side each run was on.
- The change request of the first trial was not repeated, so this does not show that later changes get easier.
- The todo app is not included, so the last scenario cannot be repeated from this repository alone.
