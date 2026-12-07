'use strict';

const path = require('node:path');
const { setTimeout: delay } = require('node:timers/promises');
const express = require('express');
const config = require('../backend/config');

const HOST = '127.0.0.1';
const PORT = 3001;
const MOCK_DELAY_MS = 500;
const FRONTEND_DIRECTORY = path.join(__dirname, '..', 'frontend');
const app = express();

function responseShape(language, error) {
  return {
    language,
    compile: {
      success: false,
      stdout: '',
      stderr: '',
      exitCode: null
    },
    run: null,
    error
  };
}

app.use(express.json({ limit: config.maxRequestBytes }));

app.post('/api/run', async (request, response) => {
  await delay(MOCK_DELAY_MS);

  const body = request.body;
  const language = body && typeof body.language === 'string' ? body.language : 'c';

  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    response.status(400).json(responseShape(language, 'Request body must be a JSON object.'));
    return;
  }
  if (!['c', 'cpp', 'java'].includes(language)) {
    response.status(400).json(responseShape(language, 'Unsupported language.'));
    return;
  }
  if (typeof body.code !== 'string') {
    response.status(400).json(responseShape(language, 'code must be a string.'));
    return;
  }

  const stdin = body.stdin === undefined ? '' : body.stdin;
  if (typeof stdin !== 'string') {
    response.status(400).json(responseShape(language, 'stdin must be a string.'));
    return;
  }
  if (Buffer.byteLength(body.code, 'utf8') > config.maxCodeBytes) {
    response.status(400).json(responseShape(language, 'Source code exceeds the configured size limit.'));
    return;
  }
  if (Buffer.byteLength(stdin, 'utf8') > config.maxStdinBytes) {
    response.status(400).json(responseShape(language, 'Standard input exceeds the configured size limit.'));
    return;
  }

  if (body.code.includes('error')) {
    response.status(200).json({
      language,
      compile: {
        success: false,
        stdout: '',
        stderr: 'Mock compilation failed: source contains "error".',
        exitCode: 1
      },
      run: null,
      error: null
    });
    return;
  }

  if (body.code.includes('while(1)') || body.code.includes('while (1)')) {
    response.status(200).json({
      language,
      compile: {
        success: true,
        stdout: '',
        stderr: '',
        exitCode: 0
      },
      run: {
        stdout: '',
        stderr: '',
        exitCode: null,
        signal: null,
        timedOut: true,
        durationMs: config.runTimeoutMs
      },
      error: null
    });
    return;
  }

  response.status(200).json({
    language,
    compile: {
      success: true,
      stdout: '',
      stderr: '',
      exitCode: 0
    },
    run: {
      stdout: stdin,
      stderr: '',
      exitCode: 0,
      signal: null,
      timedOut: false,
      durationMs: 1
    },
    error: null
  });
});

app.use(express.static(FRONTEND_DIRECTORY));

app.use((error, request, response, _next) => {
  const language = typeof request.body?.language === 'string' ? request.body.language : 'c';
  const statusCode = error.status === 413 ? 413 : 400;
  const message = statusCode === 413
    ? 'Request body exceeds the configured size limit.'
    : 'Request body must be valid JSON.';
  response.status(statusCode).json(responseShape(language, message));
});

if (require.main === module) {
  app.listen(PORT, HOST, () => {
    console.log(`Mock server listening at http://${HOST}:${PORT}`);
  });
}

module.exports = app;
