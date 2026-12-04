# TriCore C++ Compiler

This folder is the C++ implementation assigned to you for the shared TriCore compiler. Your group's decision to split implementation work across C++, C, and Java is separate from the compiler's source language: every part that is integrated must accept the same `.tri` language defined by the manual.

## Run in VS Code

1. Open this `TriCore_CPP` folder in VS Code.
2. Open `valid\basic.tri` or another `.tri` file.
3. Press `Ctrl+Shift+B` to build the compiler.
4. Choose **Terminal → Run Task → Run active TriCore file**.
5. Choose **Terminal → Run Task → Check C++ TriCore requirements** to execute the included checks.

The folder already contains the Flex/Bison generated C++ files, so you only need a working C++17 `g++` on `PATH` for the first build. If GNU Flex and Bison (or `win_flex` and `win_bison`) are installed, the build script regenerates those files from the `.l` and `.y` sources. After a successful build, the executable is saved at `bin\TriCoreCompiler.exe`.

## First-time compiler setup on Windows

If MSYS2 is installed, open the **MSYS2 UCRT64** terminal and enter:

```sh
pacman -Syu
```

If it asks you to close the terminal, close it, reopen **MSYS2 UCRT64**, and then enter:

```sh
pacman -S --needed mingw-w64-ucrt-x86_64-gcc
```

After installation, reopen this folder in VS Code and press `Ctrl+Shift+B`. The build script checks the usual MSYS2 compiler path automatically, so you do not need to edit Windows `PATH`.

You can also run from a terminal in this folder:

```bat
.\scripts\run.bat valid\basic.tri
```

## Included compiler phases

The C++ implementation includes lexical analysis, Bison syntax analysis with recovery, AST construction and printing, a scoped symbol table containing name/type/scope/declaration line, semantic checks, and Three-Address Code generation. The interpreter displays a sample program's result; it does not generate machine code. The accepted grammar is limited to the manual's required `int`, `float`, `bool`, declarations, assignments, expressions, `if`/`else`, `while`, `print expression;`, and nested blocks.

## Folder guide

- `.vscode\tasks.json`: build, run, and check tasks.
- `src\TriCoreCompiler.cpp`: C++ compiler implementation.
- `src\tricore_parser.y`: required Bison grammar.
- `lexer\tricore.l`: Flex scanner.
- `valid\` and `invalid\`: demonstration programs.
- `tests\`: valid/invalid programs, expected outputs, and a check script that saves actual run output.
- `docs\Compiler Construction Lab Project Manual.pdf`: the instructor's specification.
- `docs\PROJECT_REPORT.md`: report for this C++ implementation.
- `docs\SUBMISSION_CHECKLIST.md`: remaining evidence and group deliverables.

Before submission, build and run all checks, retain actual output and screenshots, record each member's real contribution, and make sure everyone can explain the code. Your team must also keep its shared GitHub repository and member commits up to date.

