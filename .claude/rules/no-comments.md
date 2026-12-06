# No comments

Write code that reads without comments. Make the names, the function boundaries and the types carry the meaning.

```kotlin
// Yes
fun isAmountOf(total: BigDecimal, fractionDigits: Int): Boolean
{
    val isPositive = total.signum() > 0
    val fitsTheCurrency = total.stripTrailingZeros().scale() <= fractionDigits
    return isPositive && fitsTheCurrency
}

// No
// A total is valid when positive and when it has no more decimals than the currency
fun check(t: BigDecimal, d: Int): Boolean
{
    return t.signum() > 0 && t.stripTrailingZeros().scale() <= d // no extra decimals
}
```

- Applies to production code and tests, including KDoc, `//` and `/* */` comments.
- Before writing a comment, rename or extract instead: a well-named variable, a small function, a named constant, a sealed type or an enum.
- Don't restate what the code does, don't keep commented-out code, don't leave `TODO` notes.
- A comment is allowed only for an exceptional case: a reason the code cannot show (a platform bug worked around, a constraint of an external API, a non-obvious invariant, a security choice). Say why, never what. Keep it to one or two lines.
- The `// Given`, `// When` and `// Then` markers of the `given-when-then` skill are part of the test structure, not comments.
- Existing comments stay where they are: remove them only in code you are already changing.
