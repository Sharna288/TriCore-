# C lexer

The TriCore lexer is defined in `lexer/tricore.l`. Flex generates the scanner
and GCC builds it into `build/tricore.exe`.

## Requirements

- Flex
- GCC
- Windows Command Prompt or PowerShell

## Build and run

From the repository root:

```bat
c\scripts\build.bat
c\scripts\run.bat
c\scripts\run.bat c\source\test1.tri
```
