---
name: tdd
description: Implement every bug fix and new feature test-first (red, green, refactor). Use whenever fixing a bug or adding or changing behaviour in this project.
---

# TDD for bugs and features

Write the test before the code. Write tests with the `given-when-then` skill.

## Loop

1. **Red**: write one failing test for the next small behaviour.
   - Bug: reproduce it first. The test must fail for the reason the bug exists, not for a compile error or a typo.
   - Feature: start with the simplest case, then add one case at a time.
2. **Run it** and confirm it fails with the expected message. A test that never failed proves nothing.
3. **Green**: write the least code that makes it pass. No extra behaviour.
4. **Run the tests** again and confirm they all pass.
5. **Refactor** with the tests green: remove duplication, improve names. Re-run after each step.
6. Repeat from step 1 until the feature or fix is complete.

## Rules

- No production code without a failing test that demands it.
- Bug fixes: the regression test stays in the suite and is named after the behaviour, not the ticket.
- Test at the lowest layer that can show the behaviour (domain, then application, then app). Add a higher-level test only if the bug lives in the wiring.
- Keep each step small. If green takes more than a few minutes, the test was too big: split it.
- Don't change a test to make it pass. Change it only if the requirement changed.
- Run the module's tests before finishing (`./gradlew :<module>:test`) and report the result.
- If something can't be tested first (pure UI layout, build config), say so and verify another way.
