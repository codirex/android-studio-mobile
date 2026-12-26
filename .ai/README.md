# Shared memory for agents (`.ai/`)

This folder, with `AGENTS.md`, `HANDOFF.md` and `IDEAS.md` at the root, is how several agents (and the
owner) share one understanding of the project through GitHub alone. Read `AGENTS.md` first; it makes
reading this folder mandatory.

## Layout

| Path | Purpose | Changes how often |
|---|---|---|
| `AGENTS.md` | Mandatory rules for every agent | rarely |
| `HANDOFF.md` | Hand-over from the last session: state, files, next step | every session |
| `IDEAS.md` | Idea bank (never implemented without a task) | when ideas appear |
| `.ai/project/overview.md` | What the project is, platform, stack, repositories | rarely |
| `.ai/project/architecture.md` | Modules, layers, processes | when modules change |
| `.ai/project/conventions.md` | Build, CI, code rules, owner constraints, delivery | when rules change |
| `.ai/coordination/STATUS.md` | Verified state of the project | when the state changes |
| `.ai/coordination/TASKS.md` | Task register | every session |
| `.ai/decisions/README.md` | Index of ADRs, owner decisions | when a decision is made |
| `.ai/decisions/owner-decisions.md` | Decisions the owner stated that are not ADRs | when stated |
| `.ai/knowledge/known-issues.md` | Open problems, stale documents, untested areas | when found or fixed |
| `.ai/knowledge/lessons.md` | Things that went wrong or surprised, and the fix | when learned |
| `.ai/knowledge/risks.md` | Technical risks and things not to change without reason | when found |
| `.ai/history/CHANGELOG.md` | Significant changes, newest first | every notable change |

## Labels for claims

Every statement of state carries how it is known, so an agent can decide how far to trust it:

- **verified** (with how: a CI run number, a test, a commit, a file you read),
- **owner-stated** (the owner said it; not independently checked),
- **unverified** (believed, not checked). Check before you rely on it.

## Task register

`TASKS.md` is a table. Id `T-nnn` (next free number, never reused), title, status
(`Planned | In Progress | Blocked | Completed`), priority (`High | Medium | Low`), affected files or
components, linked decisions and dependencies, last update (date and agent), and notes with the
verification. A task that is `In Progress` names who holds it and since when; if it is older than a
week with no commit, treat it as abandoned after asking the owner.

## Decisions

Technical and architectural decisions are ADRs in `docs/adr/` (template in `docs/adr/README.md`).
Next free number: see `.ai/decisions/README.md`. Decisions the owner gave in conversation are in
`.ai/decisions/owner-decisions.md`.

## Handoff protocol

At the end of a session overwrite `HANDOFF.md` with the nine items listed in it. Before you overwrite
it, copy any content that is still true and not recorded elsewhere into `TASKS.md`, `STATUS.md` or
`knowledge/`, and add a line to `history/CHANGELOG.md`. The previous handoff stays in Git history.

## Starting a session

Do not start from zero and do not redo `Completed` tasks. Read, then check Git, then work (the exact
steps are in `AGENTS.md`). If you find the documents wrong, fix them and say so in your handoff.
