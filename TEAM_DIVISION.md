# TriCore team division

This file records the module responsibilities and confirmed ownership.

| Area | Responsibility | Current repository state |
|---|---|---|
| Java (Sharna Akther, 232-115-288) | Java TriCore lexer, launcher scripts, tests, module documentation, structured lexer results | Lexer and JDK-backed Java launcher exist; this is not yet a full TriCore compiler |
| Frontend (Sharna Akther, 232-115-288) | Static compiler workspace UI and, in a later integration step, displaying backend results | HTML/CSS preview exists; no API/backend connection yet |
| C | Flex-based TriCore lexer and its build/run scripts | Basic lexer and scripts exist; output contract differs from Java JSON |
| C++ | C++ compiler/module contribution, tests, and build/run documentation | Workspace placeholder only; ownership/name and implementation need team confirmation |
| Integration | Shared `.tri` fixtures and common result schema across language modules | JSON shape documented; currently implemented by Java lexer only |

## Java lexer contribution

Sharna Akther (232-115-288) implemented the Java TriCore lexer's source-file
loading, 1-based line and column tracking, token model, supported keyword and
identifier recognition, integer and decimal-number scanning, operators and
punctuation, lexical diagnostics, readable token table, JSON output, and
focused lexer tests.

The current lexer does not yet support string literals, comments, dedicated
`true`/`false` tokens, or the `for` keyword. Empty files currently produce an
EOF token rather than an empty-file error. These are follow-up items if they
are required by the agreed language specification.

## Shared input/output contract

All modules should accept a `.tri` source file and use the same result fields
when connected to a frontend:

```json
{
  "ok": true,
  "source": "relative/or/absolute/path.tri",
  "durationMs": 1.234,
  "tokens": [
    { "type": "KEYWORD", "lexeme": "int", "line": 1, "column": 1 }
  ],
  "error": null
}
```

For failures, set `ok` to `false`, return an empty `tokens` array, and provide
an `error` object with a stable `phase` and human-readable `message`. Include
`line` and `column` when the error has a source location. Keep diagnostics on
the same structured channel in JSON mode; use process exit codes to distinguish
success, compilation/lexing failure, and invalid invocation. The backend
should invoke tools with argument lists (not shell-concatenated user input),
and the frontend should render the JSON fields rather than scrape terminal
text.

The Java lexer accepts one source path in normal mode and `--json <path>` for
this schema. C/C++ need matching adapters before the format can be considered
the team-wide contract.
