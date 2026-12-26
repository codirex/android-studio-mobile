# AGENTS.md

Mandatory instructions for **every AI agent** (any model, any tool) and every human who works on this
repository. The repository is the shared memory: no agent owns the project's memory alone, and
nothing important may live only in a chat.

## 1. Before you change anything (in this order)

1. Read this file.
2. Read [`.ai/README.md`](.ai/README.md) (how the shared memory works).
3. Read the project state: [`.ai/coordination/STATUS.md`](.ai/coordination/STATUS.md),
   [`.ai/coordination/TASKS.md`](.ai/coordination/TASKS.md) and the last handoff,
   [`HANDOFF.md`](HANDOFF.md).
4. Look at Git before you touch files: `git log -20`, `git status`, `git branch -a`, open pull
   requests, and `git log -- <path>` for every file you plan to edit.
5. Read the decisions behind the area you will change: [`.ai/decisions/README.md`](.ai/decisions/README.md)
   indexes the ADRs in `docs/adr/`. Do not propose or make a change that reverses a decision without
   writing a new ADR that says why.
6. Read [`.ai/project/conventions.md`](.ai/project/conventions.md) (build, CI, layering, policy checks,
   the owner's standing constraints).

If the documents and the code disagree, **the code wins**: check the code, then fix the document in
the same change.

## 2. Coordination

- Every piece of work has a task in `.ai/coordination/TASKS.md` (unique id `T-nnn`, status
  `Planned | In Progress | Blocked | Completed`). Add the task, or move it to `In Progress` with your
  name and the date, **before** you edit code, and push that line first so others see it.
- Before starting, check the `In Progress` tasks for the same files or components. If there is an
  overlap, do not edit those files: pick another task, or ask the owner.
- A task entry is a notice, **not a lock**. Another agent may still change the same files. Use a
  branch and a pull request when the work is large or overlaps; pull before you push; resolve
  conflicts openly and never overwrite another agent's change without reading it.
- Work outside the task's scope is not done automatically: write it in [`IDEAS.md`](IDEAS.md).

## 3. Rules that hold for all work

- A task is `Completed` only after you verified it, and the entry says how (CI run, test, device).
  Never record an unverified result as done; label such things `unverified`.
- Never delete historical records (history, handoffs, decisions, lessons). Append, or mark an item
  superseded.
- Keep every shared document short, exact and current. Do not create empty files for structure.
- Important facts are saved in the repository (decisions, risks, failed attempts and why, test
  results, things that must not change without a reason). Not in the conversation only.
- Keep the project rules in [`.ai/project/conventions.md`](.ai/project/conventions.md). The two that
  break the build or the review most often: module layering (`python3 tools/check_layering.py`) and
  the policy guard (`python3 tools/check_policies.py`). Run both before you push.
- Follow the owner's standing constraints listed in `conventions.md` (no releases or signing, builds
  only on GitHub Actions, and so on).

## 4. Before you stop (every session, even a short one)

1. Update `TASKS.md` (status, last update, how it was verified) and `STATUS.md` if the state changed.
2. Record decisions in `docs/adr/` (new ADR) or `.ai/decisions/`, and findings in `.ai/knowledge/`.
3. Add a line to `.ai/history/CHANGELOG.md` for any significant change.
4. Rewrite [`HANDOFF.md`](HANDOFF.md) so an agent with no memory of your chat can continue.
5. Push to GitHub. If you cannot write to the repository, or the push failed, say so **explicitly**
   in your final report and in `HANDOFF.md` ("Unpushed changes"); never imply that other agents can
   see local changes.

## 5. Where things are

| What | Where |
|---|---|
| How this system works | `.ai/README.md` |
| What the project is, stack, architecture, conventions | `.ai/project/` |
| Current state, task register, handoff | `.ai/coordination/`, `HANDOFF.md` |
| Decisions | `docs/adr/` (index in `.ai/decisions/`) |
| Known problems, lessons, risks | `.ai/knowledge/` |
| Idea bank | `IDEAS.md` |
| History of significant changes | `.ai/history/` |

This file is tool-neutral on purpose. Tool-specific files (for example a `CLAUDE.md`) may point here
but must not add or change rules.
