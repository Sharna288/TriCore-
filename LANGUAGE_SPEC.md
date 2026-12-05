# TriCore language specification (lexer subset)

This document describes what the Java `TriCoreLexer` recognizes. It is a
lexical subset, not a complete grammar or compiler specification. The C lexer
is a separate implementation and has not yet been checked for full
token-by-token parity.

## Supported token groups

| Group | Current spellings |
|---|---|
| Keywords | `int`, `float`, `bool`, `char`, `if`, `else`, `while`, `for`, `return`, `print` |
| Identifiers | ASCII letters or `_`, followed by ASCII letters, digits, or `_` |
| Numbers | Decimal integers and decimal fractions with digits on both sides of `.` |
| Boolean literals | `true`, `false` |
| String literals | Double-quoted strings with `\"`, `\\`, `\b`, `\f`, `\n`, `\r`, `\t`, and `\0` escapes |
| Arithmetic | `+`, `-`, `*`, `/`, `%` |
| Assignment/comparison | `=`, `==`, `!=`, `<`, `<=`, `>`, `>=` |
| Logical | `&&`, `||`, `!` |
| Punctuation | `(`, `)`, `{`, `}`, `;`, `,` |
| Comments | `//` to end of line and `/* ... */` block comments |

Whitespace and comments are skipped. CRLF and LF newlines update the 1-based
line counter; tabs count as one column. Every token includes a 1-based line
and column. An EOF token is appended after successful scanning. Empty or
whitespace-only source files, missing/unreadable files, invalid characters,
invalid string escapes, unclosed strings, and unclosed block comments produce
errors.

## Examples

Supported lexical input:

```tri
bool active = true;
for (int i = 0; i < 3; i = i + 1) {
    // line comment
    print("item\n");
}
/* block comment */
```

Unsupported input example (the standalone `@` is reported as a lexical error):

```tri
int value = 1 @ 2;
```

## Current boundaries

- Character literals, arrays, function declarations, and other unlisted tokens
  are not implemented by the Java lexer.
- The lexer does not validate statement structure, variable declarations,
  types, or program meaning.
- A parser, semantic analyzer, and code generator/interpreter are future
  stages. The `.java` files are handled by the separate JDK-backed launcher;
  this lexer scans TriCore source and is not a Java-language lexer.
- The C lexer currently uses a different, simpler text output and should be
  aligned with the shared JSON result contract before frontend integration.
