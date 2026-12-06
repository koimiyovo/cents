---
name: given-when-then
description: Write or refactor tests using the Given / When / Then structure. Use whenever adding, reviewing or rewriting unit tests in this project (JUnit 5, AssertJ, Kotlin).
---

# Given / When / Then tests

## Structure

Every test has three visibly separate blocks, in this order, each marked with a `// Given`, `// When`, `// Then` comment and separated by a blank line:

```kotlin
@Test
fun `given a negative amount when validating the form then it is rejected`()
{
    // Given
    val form = TransactionForm(amount = "-5")

    // When
    val result = validator.validate(form)

    // Then
    assertThat(result).isEqualTo(Invalid.NegativeAmount)
}
```

- **Given**: the state and inputs only (fixtures, fakes, stubs). No action, no assertion.
- **When**: exactly one action, the behaviour under test. One call, one line when possible.
- **Then**: assertions on the outcome only. No further action.
- Drop `// Given` if there is no setup. Never drop `When` or `Then`.

## Rules

- One behaviour per test. If `Then` checks unrelated things, split the test.
- Name the test with the same three parts as its body, as a backtick sentence: `` `given <the state> when <the action> then <the outcome>` ``, e.g. `` `given a negative amount when validating the form then it is rejected` ``. Not `test1`, not `testValidate`.
- The name and the three blocks tell the same story: the `given` part names what `// Given` sets up, the `when` part is the one action of `// When`, the `then` part is what `// Then` asserts.
- A test with no `// Given` is named `` `when <the action> then <the outcome>` ``.
- Share constants through private properties; build per-test data in `Given`. Keep tests independent: no order, no shared mutable state.
- Prefer fakes over mocks. Assert on results and state, not on interactions, unless the interaction is the behaviour.
- Assert with AssertJ (`assertThat`). Coroutines: `runTest`; view models: `@ExtendWith(MainDispatcherExtension::class)`.
- Brace style follows the project: opening brace on its own line.
- Don't assert on the implementation (private details, call order). Assert on what a caller can observe.
- A test fails for one reason only, and its name says which.
