'use strict';

const fs = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const config = require('../config');
const { execute } = require('./util/execute');

function emptyCompile() {
  return { success: false, stdout: '', stderr: '', exitCode: null };
}

function response(compile = emptyCompile(), run = null, error = null) {
  return { language: 'cpp', compile, run, error };
}

function cleanCompilerText(text, tempDir) {
  if (!tempDir || !text) return text || '';

  const variants = [tempDir, tempDir.replaceAll('\\', '/')];
  let cleaned = text;

  for (const value of variants) {
    cleaned = cleaned.replaceAll(value, '<temp>');
  }

  return cleaned;
}

function spawnFailureMessage(code, program) {
  if (code === 'ENOENT') return `${program} is unavailable on PATH.`;
  if (code === 'EACCES') {
    return `${program} could not be started because permission was denied.`;
  }
  return `${program} could not be started (${code || 'unknown process error'}).`;
}

async function run(input = {}) {
  let tempDir;
  let compile = emptyCompile();

  try {
    if (!input || typeof input !== 'object' || Array.isArray(input)) {
      return response(compile, null, 'The C++ runner input must be an object.');
    }

    const { code } = input;
    const stdin = input.stdin ?? '';

    if (typeof code !== 'string') {
      return response(compile, null, 'The C++ source must be a string.');
    }
    if (Buffer.byteLength(code, 'utf8') > config.maxCodeBytes) {
      return response(compile, null, 'C++ source exceeds the 64 KB limit.');
    }
    if (typeof stdin !== 'string') {
      return response(compile, null, 'stdin must be a string.');
    }
    if (Buffer.byteLength(stdin, 'utf8') > config.maxStdinBytes) {
      return response(compile, null, 'stdin exceeds the 16 KB limit.');
    }

    tempDir = await fs.mkdtemp(path.join(os.tmpdir(), 'cpp-run-'));
    await fs.writeFile(path.join(tempDir, 'main.cpp'), code, {
      encoding: 'utf8',
      flag: 'wx'
    });

    const binaryName = process.platform === 'win32' ? 'main.out.exe' : 'main.out';
    const compiled = await execute('g++', [
      'main.cpp',
      '-o',
      binaryName,
      '-std=c++17',
      '-O2',
      '-Wall',
      '-Wextra'
    ], {
      cwd: tempDir,
      stdin: '',
      timeoutMs: config.compileTimeoutMs,
      maxOutputBytes: config.maxOutputBytes
    });

    compile = {
      success: !compiled.error && !compiled.timedOut && compiled.exitCode === 0,
      stdout: cleanCompilerText(compiled.stdout, tempDir),
      stderr: cleanCompilerText(compiled.stderr, tempDir),
      exitCode: compiled.exitCode
    };

    if (compiled.error) {
      return response(compile, null, spawnFailureMessage(compiled.error.code, 'g++'));
    }
    if (compiled.timedOut) {
      compile.stderr += `${compile.stderr ? '\n' : ''}Compilation timed out after ${
        config.compileTimeoutMs / 1000
      } seconds.`;
      return response(compile, null, null);
    }
    if (!compile.success) {
      return response(compile, null, null);
    }

    const programPath = path.join(tempDir, binaryName);
    const execution = await execute(programPath, [], {
      cwd: tempDir,
      stdin,
      timeoutMs: config.runTimeoutMs,
      maxOutputBytes: config.maxOutputBytes,
      resourceLimits: true,
      onWarning: message => console.warn(`[cpp-runner] ${message}`)
    });

    if (execution.error) {
      return response(
        compile,
        null,
        spawnFailureMessage(execution.error.code, 'compiled C++ program')
      );
    }

    return response(compile, {
      stdout: execution.stdout,
      stderr: execution.stderr,
      exitCode: execution.exitCode,
      signal: execution.signal,
      timedOut: execution.timedOut,
      durationMs: execution.durationMs
    }, null);
  } catch (error) {
    const safeCode = error && error.code ? String(error.code) : 'INTERNAL_ERROR';
    return response(compile, null, `C++ runner internal error (${safeCode}).`);
  } finally {
    if (tempDir) {
      try {
        await fs.rm(tempDir, {
          recursive: true,
          force: true,
          maxRetries: 2,
          retryDelay: 50
        });
      } catch (error) {
        console.warn(
          `[cpp-runner] Temporary directory cleanup failed (${error.code || 'unknown error'}).`
        );
      }
    }
  }
}

module.exports = { language: 'cpp', run };