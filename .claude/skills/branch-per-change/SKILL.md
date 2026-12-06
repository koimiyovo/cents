---
name: branch-per-change
description: Start every bug fix and every new feature on a new short-lived git branch, never on main (trunk-based development). Use before writing any code or test for a bug or a feature in this project.
---

# One short-lived branch per bug or feature

The project works trunk-based (see the `trunk-based-development` rule): `main` is the trunk, branches are short-lived. Never fix a bug or add a feature directly on `main`. Create the branch first, then follow the `tdd` skill.

## Steps

1. **Check where you are**: `git branch --show-current` and `git status --short`.
   - Uncommitted changes that belong to something else: stop and ask what to do with them. Don't stash, discard or carry them onto the new branch without asking.
2. **Update main** when a remote exists: `git switch main && git pull --ff-only`.
3. **Create the branch** from `main`: `git switch -c <name>`.
4. **Work in small steps**, each one leaving the build and `./gradlew test` green, with a commit per step. A big feature is cut into several branches, not one long one.
5. **Before merging**: `./gradlew test` passes and the branch is up to date with `main`.
6. **Merge the same day**, only when the user asks for it (or asks to open a pull request). Then delete the branch.

## Name

`<type>/<short-kebab-description>`:

- `fix/` for a bug, e.g. `fix/search-field-drops-characters`
- `feature/` for a new feature, e.g. `feature/recurring-transaction-end-date`

Describe the behaviour, not the file or the class touched.

## Rules

- One bug or one feature per branch. A second one starts a second branch from `main`.
- Already on a branch made for the same bug or feature: keep working on it, don't create another.
- On `main` with the work already started: create the branch now (`git switch -c <name>`), the changes follow you; then say so.
- A half-finished feature must stay unreachable from the UI until it is complete, so that each merge leaves `main` shippable.
- Refactors, dependency updates and rule or skill changes are not covered: ask if unsure.
