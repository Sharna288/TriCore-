# TriCore language specification (current subset)

This document describes what the Java `TriCoreLexer` currently recognizes. It
is a lexical subset, not a complete grammar or compiler specification. The C
lexer is a separate implementation and has not yet been checked for full
token-by-token parity.

## Supported token groups

| Group | Current spellings |
|---|---|
| Keywords | `int`, `float`, `bool`, `char`, `if`, `else`, `while`, `return`, `print` |
| Identifiers | ASCII letters or `_`, followed by ASCII letters, digits, or `_` |
| Numbers | Decimal integers and decimal fractions with digits on both sides of `.` |
| Arithmetic | `+`, `-`, `*`, `/`, `%` |
| Assignment/comparison | `=`, `==`, `!=`, `<`, `<=`, `>`, `>=` |
| Logical | `&&`, `||`, `!` |
| Punctuation | `(`, `)`, `{`, `}`, `;`, `,` |

Whitespace is ignored. Every token includes a 1-based line and column. An EOF
token is appended after successful scanning.

## Examples

Supported lexical input:

```tri
int age = 20;
if (age >= 18) {
    print(age);
}
```

Unsupported input example (the standalone `@` is reported as a lexical error):

```tri
int value = 1 @ 2;
```

## Current boundaries

- Strings, character literals, comments, arrays, function declarations, and
  other unlisted tokens are not implemented by the Java lexer.
- The lexer does not validate statement structure, variable declarations,
  types, or program meaning.
- A parser, semantic analyzer, and code generator/interpreter are future
  stages; Java's `javac` is only used by the separate `.java` launcher.
- The C lexer currently uses a different, simpler text output and should be
  aligned with the shared JSON result contract before frontend integration.
