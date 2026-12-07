# TriCore C++ Compiler

This folder contains the C++ implementation of the shared TriCore compiler.
The compiler reads a `.tri` source file, recognizes the language's lexical
elements, parses declarations and statements, checks basic variable usage, and
interprets supported programs.

## Implemented features

- `int`, `float`, `bool`, `char`, and `string` declarations
- Integer, float, boolean, character, and string literals
- Arithmetic: `+`, `-`, `*`, `/`, and `%`
- Comparisons: `==`, `!=`, `<`, `<=`, `>`, `>=`
- Logical operators: `&&`, `||`, and `!`
- Assignment statements
- `print(expression);`
- `if` / `else`
- `while`
- Nested blocks
- Line comments (`//`) and block comments (`/* ... */`)
- Division-by-zero and undefined-variable errors
- Lexical and syntax-error reporting

The C++ source used by the build is
[src/TriCoreCompiler.cpp](src/TriCoreCompiler.cpp). Separate Flex/Bison source
descriptions are provided in [lexer/tricore.l](lexer/tricore.l) and
[src/tricore_parser.y](src/tricore_parser.y).

## Requirements

- Windows
- A C++ compiler with C++11 support
- G++ available on `PATH`

The build script also checks `C:\msys64\ucrt64\bin\g++.exe`.

## Build

From the repository root:

```bat
cd TriCore_CPP
scripts\build.bat
```

The executable is created at:

```text
TriCore_CPP\bin\TriCoreCompiler.exe
```

## Run

```bat
scripts\run.bat valid\basic.tri
scripts\run.bat valid\expressions.tri
```

Or run the executable directly:

```bat
bin\TriCoreCompiler.exe valid\basic.tri
```

## Example

```tri
int count = 3;

while (count > 0) {
    print(count);
    count = count - 1;
}

bool ready = true;
if (ready) {
    print("TriCore C++ compiler ready");
}
```

## Tests

Run valid and invalid fixture checks:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tests\run_tests.ps1
```

The test script builds the compiler, runs all valid programs, and verifies that
the lexical/syntax error fixtures fail.

## Folder layout

```text
TriCore_CPP/
|-- src/
|   |-- TriCoreCompiler.cpp
|   `-- tricore_parser.y
|-- lexer/
|   `-- tricore.l
|-- scripts/
|   |-- build.bat
|   `-- run.bat
|-- valid/
|   |-- basic.tri
|   `-- expressions.tri
|-- invalid/
|   |-- lexical_error.tri
|   `-- syntax_error.tri
|-- tests/
|   `-- run_tests.ps1
`-- bin/
    `-- TriCoreCompiler.exe
```
