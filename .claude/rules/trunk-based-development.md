# Trunk-based development

`main` is the trunk. It always builds and `./gradlew test` always passes on it.

- Work happens on short-lived branches, one per bug or feature (see the `branch-per-change` skill).
- A branch lives hours, not days: aim to merge it into `main` the day it was created.
- Cut a big feature into small steps that each leave `main` working; merge each step on its own. Don't keep a long-running feature branch.
- A half-finished feature must not change what the user sees: keep it unreachable from the UI until it is complete.
- Before merging: `./gradlew test` passes on the branch, and the branch is up to date with `main`.
- Rebase on `main` (or merge `main` into the branch) often, so conflicts stay small.
- Delete the branch once it is merged.
- Never commit to `main` directly, and never merge into it without being asked to.
