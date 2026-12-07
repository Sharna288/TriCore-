'use strict';

const assert = require('node:assert/strict');
const { spawnSync } = require('node:child_process');
const test = require('node:test');
const cpp = require('../runners/cpp');

const compilerCheck = spawnSync('g++', ['--version'], { shell: false, stdio: 'ignore' });
const hasGxx = !compilerCheck.error && compilerCheck.status === 0;
const isPosix = process.platform !== 'win32';
const hasPrlimit = process.platform === 'linux' &&
  !spawnSync('prlimit', ['--version'], { shell: false, stdio: 'ignore' }).error;
const canSafelyTestForkLimit = hasPrlimit &&
  typeof process.getuid === 'function' && process.getuid() !== 0;
const cppTest = (name, fn, options = {}) => test(name, { skip: !hasGxx || options.skip }, fn);

test('returns a response instead of throwing for malformed runner input', async () => {
  const result = await cpp.run(null);
  assert.equal(result.language, 'cpp');
  assert.equal(result.compile.success, false);
  assert.equal(result.run, null);
  assert.match(result.error, /input must be an object/i);
});

cppTest('returns the documented success shape and supports C++17 STL', async () => {
  const result = await cpp.run({
    code: '#include <algorithm>\n#include <iostream>\n#include <string>\n#include <vector>\nint main(){std::vector<int> v{3,1,2}; std::sort(v.begin(),v.end()); std::cout << std::string("ok") << v[0];}',
    stdin: ''
  });
  assert.equal(result.language, 'cpp');
  assert.equal(result.error, null);
  assert.equal(result.compile.success, true);
  assert.equal(result.run.stdout, 'ok1');
  assert.equal(result.run.exitCode, 0);
  assert.equal(result.run.signal, null);
  assert.equal(result.run.timedOut, false);
  assert.equal(typeof result.run.durationMs, 'number');
});

cppTest('passes stdin and closes it at EOF', async () => {
  const result = await cpp.run({
    code: '#include <iostream>\n#include <string>\nint main(){std::string s; std::getline(std::cin,s); std::cout << s;} ',
    stdin: 'hello from stdin\n'
  });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.stdout, 'hello from stdin');
});

cppTest('supports formatted std::cin input', async () => {
  const result = await cpp.run({
    code: '#include <iostream>\nint main(){int value=0; std::cin >> value; std::cout << value+1;} ',
    stdin: '41'
  });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.stdout, '42');
});

cppTest('stdin with no input reaches EOF instead of hanging', async () => {
  const result = await cpp.run({
    code: '#include <iostream>\n#include <string>\nint main(){std::string s; if(!std::getline(std::cin,s)) std::cout << "EOF";} '
  });
  assert.equal(result.run.stdout, 'EOF');
  assert.equal(result.run.timedOut, false);
});

cppTest('keeps compiler warnings when compilation succeeds', async () => {
  const result = await cpp.run({ code: 'int main(){int unused=1; return 0;}' });
  assert.equal(result.compile.success, true);
  assert.match(result.compile.stderr, /unused/i);
  assert.equal(result.run.exitCode, 0);
});

cppTest('reports syntax errors and skips execution', async () => {
  const result = await cpp.run({ code: 'int main( { return 0; }' });
  assert.equal(result.compile.success, false);
  assert.match(result.compile.stderr, /error/i);
  assert.equal(result.run, null);
});

cppTest('reports a missing main as a linker failure', async () => {
  const result = await cpp.run({ code: 'int helper(){return 1;}' });
  assert.equal(result.compile.success, false);
  assert.match(result.compile.stderr, /undefined reference|undefined symbol|entry point/i);
  assert.equal(result.run, null);
});

cppTest('preserves a non-zero return code', async () => {
  const result = await cpp.run({ code: 'int main(){return 7;}' });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.exitCode, 7);
});

cppTest('normal exit preserves output without a trailing newline', async () => {
  const result = await cpp.run({ code: '#include <iostream>\nint main(){std::cout << "no newline";}' });
  assert.equal(result.run.stdout, 'no newline');
});

cppTest('handles UTF-8 source/output and CRLF source lines', async () => {
  const code = '#include <iostream>\r\nint main(){std::cout << "café";}\r\n';
  const result = await cpp.run({ code });
  assert.equal(result.compile.success, true);
  assert.equal(result.run.stdout, 'café');
});

cppTest('marks an infinite loop as timed out', async () => {
  const result = await cpp.run({ code: 'int main(){while(true){} }' });
  assert.equal(result.run.timedOut, true);
  assert.equal(result.run.exitCode, null);
}, { skip: false });

cppTest('caps and marks output floods', async () => {
  const result = await cpp.run({ code: '#include <iostream>\nint main(){while(true) std::cout << "xxxxxxxxxxxxxxxx";}' });
  assert.ok(result.run.stdout.includes('[output truncated]') || result.run.stderr.includes('[output truncated]'));
});

cppTest('reports a segmentation fault signal on POSIX', async () => {
  const result = await cpp.run({ code: 'int main(){volatile int* p=nullptr; *p=1;}' });
  assert.equal(result.run.signal, 'SIGSEGV');
}, { skip: !isPosix });

cppTest('reports an unhandled exception signal on POSIX', async () => {
  const result = await cpp.run({
    code: '#include <stdexcept>\nint main(){throw std::runtime_error("fail");}'
  });
  assert.equal(result.run.signal, 'SIGABRT');
}, { skip: !isPosix });

cppTest('does not leak the temporary directory in compiler diagnostics', async () => {
  const result = await cpp.run({ code: 'int main( { return 0; }' });
  assert.equal(result.compile.success, false);
  assert.doesNotMatch(result.compile.stderr, /cpp-run-/i);
});

cppTest('keeps a fork bomb within the Linux process limit', async () => {
  const result = await cpp.run({
    code: '#include <unistd.h>\nint main(){while(true){fork();}}'
  });
  assert.ok(result.run.timedOut || result.run.signal || result.run.exitCode !== 0);
}, { skip: !canSafelyTestForkLimit });
