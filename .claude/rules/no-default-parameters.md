# No default parameters

Never give a parameter a default value, in functions, methods or class constructors. The caller passes every argument explicitly.

```kotlin
// Yes
class Wallet(val name: String, val currency: String)

fun format(amount: Int, currency: String): String
{
    return "$amount $currency"
}

// No
class Wallet(val name: String, val currency: String = "EUR")

fun format(amount: Int, currency: String = "EUR"): String
{
    return "$amount $currency"
}
```

- Applies to production code and tests, including data classes, private helpers and test builders.
- If two call shapes are needed, write two named functions or an overload, not a default.
- Nullable parameters (`String?`) are fine, but they must be passed explicitly too.
- Don't add `@JvmOverloads`.
