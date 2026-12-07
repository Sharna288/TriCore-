'use strict';

const fs = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const { StringDecoder } = require('node:string_decoder');
const {
  compileTimeoutMs,
  maxCodeBytes,
  maxOutputBytes,
  maxStdinBytes,
  runTimeoutMs
} = require('../config');
const { execute } = require('./util/execute');

function emptyCompile() {
  return { success: false, stdout: '', stderr: '', exitCode: null };
}

function response(compile = emptyCompile(), run = null, error = null) {
  return { language: 'c', compile, run, error };
}

function appendDiagnostic(text, diagnostic) {
  const addition = `${text ? '\n' : ''}${diagnostic}`;
  const combined = Buffer.from(text + addition, 'utf8');
  if (combined.length <= maxOutputBytes) return combined.toString('utf8');

  const marker = Buffer.from('\n[output truncated]', 'utf8');
  const prefix = combined.subarray(0, maxOutputBytes - marker.length);
  return new StringDecoder('utf8').end(prefix) + marker.toString('utf8');
}

function cleanCompilerText(text, temporaryDirectory) {
  if (!text || !temporaryDirectory) return text || '';
  return text.split(temporaryDirectory).join('<temp>')
    .split(temporaryDirectory.replaceAll('\\', '/')).join('<temp>');
}

function spawnFailureMessage(error, program) {
  if (error?.code === 'ENOENT') return `${program} is unavailable on PATH.`;
  if (error?.code === 'EACCES') return `${program} could not be started because permission was denied.`;
  return `${program} could not be started (${error?.code || 'unknown process error'}).`;
}

async function run(input = {}) {
  let temporaryDirectory;
  let compile = emptyCompile();

  if (!input || typeof input !== 'object' || Array.isArray(input)) {
    return response(compile, null, 'The C runner input must be an object.');
  }

  const { code } = input;
  const stdin = input.stdin ?? '';
  if (typeof code !== 'string') {
    return response(compile, null, 'The C source must be a string.');
  }
  if (Buffer.byteLength(code, 'utf8') > maxCodeBytes) {
    return response(compile, null, `C source exceeds the ${maxCodeBytes} byte limit.`);
  }
  if (typeof stdin !== 'string') {
    return response(compile, null, 'stdin must be a string.');
  }
  if (Buffer.byteLength(stdin, 'utf8') > maxStdinBytes) {
    return response(compile, null, `stdin exceeds the ${maxStdinBytes} byte limit.`);
  }

  let result;
  try {
    temporaryDirectory = await fs.mkdtemp(path.join(os.tmpdir(), 'c-run-'));
    await fs.writeFile(path.join(temporaryDirectory, 'main.c'), code, {
      encoding: 'utf8',
      flag: 'wx'
    });

    const executableName = process.platform === 'win32' ? 'main.out.exe' : 'main.out';
    const compilation = await execute('gcc', [
      'main.c', '-o', executableName, '-std=c11', '-O2', '-Wall', '-Wextra', '-lm'
    ], {
      cwd: temporaryDirectory,
      input: '',
      timeoutMs: compileTimeoutMs,
      maxOutputBytes
    });

    compile = {
      success: !compilation.error
        && !compilation.timedOut
        && !compilation.outputLimitExceeded
        && compilation.exitCode === 0,
      stdout: cleanCompilerText(compilation.stdout, temporaryDirectory),
      stderr: cleanCompilerText(compilation.stderr, temporaryDirectory),
      exitCode: compilation.exitCode
    };

    if (compilation.error) {
      result = response(compile, null, spawnFailureMessage(compilation.error, 'gcc'));
    } else if (compilation.timedOut) {
      compile.stderr = appendDiagnostic(
        compile.stderr,
        `Compilation timed out after ${compileTimeoutMs / 1000} seconds.`
      );
      result = response(compile, null, null);
    } else if (compilation.outputLimitExceeded || !compile.success) {
      result = response(compile, null, null);
    } else {
      const execution = await execute(path.join(temporaryDirectory, executableName), [], {
        cwd: temporaryDirectory,
        input: stdin,
        timeoutMs: runTimeoutMs,
        maxOutputBytes,
        resourceLimits: true
      });

      if (execution.error) {
        result = response(compile, null, spawnFailureMessage(execution.error, 'compiled C program'));
      } else {
        result = response(compile, {
          stdout: execution.stdout,
          stderr: execution.stderr,
          exitCode: execution.exitCode,
          signal: execution.signal,
          timedOut: execution.timedOut,
          durationMs: execution.durationMs
        }, null);
      }
    }
  } catch (error) {
    const code = error && error.code ? String(error.code) : 'INTERNAL_ERROR';
    result = response(compile, null, `C runner internal error (${code}).`);
  } finally {
    if (temporaryDirectory) {
      try {
        await fs.rm(temporaryDirectory, {
          recursive: true,
          force: true
        });
      } catch (error) {
        console.warn(`[c-runner] Temporary directory cleanup failed (${error.code || 'unknown error'}).`);
        result = response(compile, null, 'C runner could not clean up its temporary files.');
      }
    }
  }

  return result || response(compile, null, 'C runner did not produce a result.');
}

module.exports = { language: 'c', run };
