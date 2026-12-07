# TriCore Java language subset

This describes the `.tri` syntax currently implemented by the Java lexer,
parser, semantic analyzer, interpreter, and optional JVM code-generation path.
It is not a claim that the separate C or C++ modules implement the same
grammar.

## Types and values

- Scalar types: `int`, `float`, `bool`, `char`, and `string`.
- One-dimensional typed arrays: `int[]`, `float[]`, `bool[]`, `char[]`, and
  `string[]`.
- Integer values widen to `float`; other implicit conversions are rejected.
- Uninitialized scalars use `0`, `0.0`, `false`, `'\0'`, or `""`.
- Uninitialized arrays are empty. Array literals infer element type from their
  declaration, assignment target, function parameter, or return type.

## Statements and expressions

The Java implementation supports declarations, assignment, arithmetic,
comparison and logical expressions, blocks, `if`/`else`, `while`, `for`,
`print(expression);`, and `return`. Line and block comments are supported.

Functions are declared at top level with a return type or `void`:

```tri
int sum(int left, int right) {
    return left + right;
}

void showTotal() {
    print(sum(2, 3));
}
```

Non-void functions must return a value on every path. Functions support
recursion, parameters, local scopes, and access to top-level variables.

Arrays use a typed declaration and literal, with integer indexing:

```tri
int[] values = [10, 20, 30];
values[1] = values[0] + 5;
print(values[1]);
```

Arrays can be passed to and returned from functions. Only one-dimensional
arrays and literal-based initialization are supported; there is no `.length`
property or dynamic allocation syntax yet.

## Execution and JVM output

By default, the Java TriCore compiler interprets valid programs. It limits
execution to 100,000 steps, 256 nested function calls, and 64 KB of output.
Division by zero and out-of-bounds array access report runtime errors with
source locations.

The Java compiler can also generate `TriCoreGenerated.java` and
`TriCoreGenerated.class` using the installed JDK compiler. This is Java-source
translation followed by `javac`, not a direct JVM bytecode emitter. In
`--compile` mode, a separate conservative optimizer folds constant literal
expressions before Java source generation; it leaves division-by-zero
expressions untouched so they remain runtime errors. Generated classes are not
subject to the interpreter's execution limits.

## Lexer details

The Java lexer recognizes the keywords `int`, `float`, `bool`, `char`,
`string`, `void`, `if`, `else`, `while`, `for`, `return`, and `print`.
Identifiers use ASCII letters or `_`, followed by ASCII letters, digits, or
`_`. It recognizes decimal integers/fractions, boolean, character, and string
literals, arithmetic/comparison/logical operators, brackets and punctuation.
String and character escapes include `\"`, `\'`, `\\`, `\b`, `\f`, `\n`,
`\r`, `\t`, and `\0`.

Whitespace and comments are skipped. CRLF and LF newlines update 1-based line
positions; tabs count as one column. An EOF token is appended after successful
scanning. Empty or whitespace-only source files, missing/unreadable files,
invalid characters, invalid escapes, unterminated strings, and unterminated
block comments produce errors.

The separate C lexer remains unchanged and is not guaranteed token-for-token
parity with this Java implementation.
