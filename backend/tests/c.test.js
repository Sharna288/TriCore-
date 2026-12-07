'use strict';

const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const { test } = require('node:test');
const config = require('../config');
const { run } = require('../runners/c');

const gccAvailable = spawnSync('gcc', ['--version'], {
  encoding: 'utf8',
  windowsHide: true
}).status === 0;
const gccSkip = gccAvailable ? false : 'gcc is required for C runner tests';
const newline = process.platform === 'win32' ? '\r\n' : '\n';
const prlimitAvailable = process.platform === 'linux'
  && spawnSync('prlimit', ['--version'], { encoding: 'utf8' }).status === 0;
const forkBombCanBeTested = prlimitAvailable && process.geteuid?.() !== 0;

test('compiles C11 and feeds stdin to scanf and fgets', { skip: gccSkip }, async () => {
  const scanResult = await run({
    code: '#include <stdio.h>\nint main(void) { int value = 0; if (scanf("%d", &value) != 1) return 2; printf("%d\\n", value * 2); return 0; }',
    stdin: '21\n'
  });
  assert.equal(scanResult.error, null);
  assert.equal(scanResult.compile.success, true);
  assert.equal(scanResult.run.stdout, `42${newline}`);

  const lineResult = await run({
    code: '#include <stdio.h>\nint main(void) { char line[32]; if (!fgets(line, sizeof line, stdin)) return 2; fputs(line, stdout); return 0; }',
    stdin: 'hello from stdin\n'
  });
  assert.equal(lineResult.error, null);
  assert.equal(lineResult.run.stdout, `hello from stdin${newline}`);
});

test('closes empty stdin so reads receive EOF', { skip: gccSkip }, async () => {
  const result = await run({
    code: '#include <stdio.h>\nint main(void) { int value = 0; printf("%d", scanf("%d", &value)); return 0; }'
  });
  assert.equal(result.error, null);
  assert.equal(result.run.stdout, '-1');
});

test('times out an infinite loop', { skip: gccSkip }, async () => {
  const result = await run({ code: 'int main(void) { while (1) {} }' });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.timedOut, true);
});

test('caps output floods and adds the truncation marker', { skip: gccSkip }, async () => {
  const result = await run({ code: '#include <stdio.h>\nint main(void) { while (1) printf("x"); }' });
  assert.equal(result.compile.success, true);
  assert.ok(Buffer.byteLength(result.run.stdout, 'utf8') <= config.maxOutputBytes);
  assert.ok(result.run.stdout.endsWith('[output truncated]'));

  const stderrResult = await run({ code: '#include <stdio.h>\nint main(void) { while (1) fprintf(stderr, "y"); }' });
  assert.equal(stderrResult.compile.success, true);
  assert.ok(Buffer.byteLength(stderrResult.run.stderr, 'utf8') <= config.maxOutputBytes);
  assert.ok(stderrResult.run.stderr.endsWith('[output truncated]'));
});

test('reports a segmentation fault signal on POSIX', {
  skip: !gccAvailable ? 'gcc is required for C runner tests'
    : process.platform === 'win32' ? 'Windows does not report POSIX SIGSEGV signals' : false
}, async () => {
  const result = await run({ code: 'int main(void) { *(int *)0 = 1; return 0; }' });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.signal, 'SIGSEGV');
  assert.equal(result.run.exitCode, null);
});

test('preserves a non-zero main return code', { skip: gccSkip }, async () => {
  const result = await run({ code: 'int main(void) { return 7; }' });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.exitCode, 7);
});

test('returns GCC diagnostics and no run result for syntax errors', { skip: gccSkip }, async () => {
  const result = await run({ code: 'int main(void) { this is not C; }' });
  assert.equal(result.compile.success, false);
  assert.match(result.compile.stderr, /error:/i);
  assert.doesNotMatch(result.compile.stderr, /c-run-/i);
  assert.equal(result.run, null);
});

test('returns a linker diagnostic when main is missing', { skip: gccSkip }, async () => {
  const result = await run({ code: 'int helper(void) { return 1; }' });
  assert.equal(result.compile.success, false);
  assert.match(result.compile.stderr, /main|undefined reference|entry point/i);
  assert.equal(result.run, null);
});

test('returns stdout even when printf has no trailing newline', { skip: gccSkip }, async () => {
  const result = await run({ code: '#include <stdio.h>\nint main(void) { printf("no newline"); return 0; }' });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.stdout, 'no newline');
});

test('supports UTF-8 source and output with CRLF source lines', { skip: gccSkip }, async () => {
  const code = [
    '#include <stdio.h>',
    'int main(void) {',
    '    printf("বাংলা ✓");',
    '    return 0;',
    '}'
  ].join('\r\n');
  const result = await run({ code });
  assert.equal(result.compile.success, true, result.compile.stderr);
  assert.equal(result.run.stdout, 'বাংলা ✓');
});

test('returns compiler warnings when compilation succeeds', { skip: gccSkip }, async () => {
  const result = await run({ code: 'int main(void) { int unused = 1; return 0; }' });
  assert.equal(result.compile.success, true);
  assert.match(result.compile.stderr, /warning:/i);
  assert.equal(result.run.exitCode, 0);
});

test('limits fork-bomb process creation on Linux with prlimit', {
  skip: forkBombCanBeTested ? false
    : 'requires Linux prlimit and a non-root test user'
}, async () => {
  const result = await run({
    code: '#include <unistd.h>\nint main(void) { while (fork() >= 0) {} return 0; }'
  });
  assert.equal(result.error, null);
  assert.equal(result.compile.success, true);
  assert.equal(result.run.timedOut, false);
});
