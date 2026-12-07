'use strict';

// Switch this single value to '/api/run' when using the real backend.
const API_URL = 'http://localhost:3001/api/run';

const LANGUAGE_NAMES = Object.freeze({ c: 'C', cpp: 'C++', java: 'Java' });
const FALLBACK_TEMPLATES = Object.freeze({
  c: '#include <stdio.h>\n\nint main(void) {\n    printf("Hello, World!\\n");\n    return 0;\n}\n',
  cpp: '#include <iostream>\n\nint main() {\n    std::cout << "Hello, World!\\n";\n    return 0;\n}\n',
  java: 'public class Main {\n    public static void main(String[] args) {\n        System.out.println("Hello, World!");\n    }\n}\n'
});

const form = document.querySelector('#run-form');
const languageSelect = document.querySelector('#language-select');
const languageChip = document.querySelector('#language-chip');
const codeEditor = document.querySelector('#code-editor');
const stdinInput = document.querySelector('#stdin-input');
const templateStatus = document.querySelector('#template-status');
const runButton = document.querySelector('#run-button');
const runButtonLabel = document.querySelector('#run-button-label');
const runStatus = document.querySelector('#run-status');
const compileSection = document.querySelector('#compile-section');
const compileOutput = document.querySelector('#compile-output');
const programOutput = document.querySelector('#program-output');
const errorOutput = document.querySelector('#error-output');
const templateCache = new Map();

let activeLanguage = languageSelect.value;
let templateBaseline = '';
let isRunning = false;
let isTemplateLoading = false;

function updateControls() {
  const isBusy = isRunning || isTemplateLoading;
  runButton.disabled = isBusy;
  languageSelect.disabled = isBusy;
  codeEditor.disabled = isTemplateLoading;
  runButtonLabel.textContent = isRunning ? 'Running...' : 'Run';
}

function setStatus(message, kind = 'neutral') {
  runStatus.textContent = message;
  runStatus.classList.toggle('is-error', kind === 'error');
  runStatus.classList.toggle('is-success', kind === 'success');
}

function setOutput(element, value, placeholder = false) {
  element.textContent = value;
  element.classList.toggle('is-placeholder', placeholder);
}

function clearOutput() {
  compileSection.classList.remove('is-error');
  compileOutput.classList.remove('is-error');
  setOutput(compileOutput, 'No compiler output yet.', true);
  setOutput(programOutput, 'No program output yet.', true);
  setOutput(errorOutput, 'No errors.', true);
  setStatus('Run your code to see the result.');
}

async function getTemplate(language) {
  if (templateCache.has(language)) return templateCache.get(language);

  try {
    const templateUrl = new URL(`templates/${language}.txt`, window.location.href);
    const response = await fetch(templateUrl, { cache: 'no-store' });
    if (!response.ok) throw new Error('Template file is unavailable.');

    const template = await response.text();
    if (!template.trim()) throw new Error('Template file is empty.');

    const result = { code: template, isFallback: false };
    templateCache.set(language, result);
    return result;
  } catch {
    const result = { code: FALLBACK_TEMPLATES[language], isFallback: true };
    templateCache.set(language, result);
    return result;
  }
}

function updateTemplateStatus(isFallback = false) {
  const name = LANGUAGE_NAMES[activeLanguage];
  const isEdited = codeEditor.value !== templateBaseline;
  templateStatus.textContent = isEdited
    ? `Edited ${name} template`
    : isFallback ? `Built-in ${name} starter` : `${name} starter template`;
  templateStatus.classList.toggle('is-edited', isEdited);
}

async function loadLanguageTemplate(language) {
  isTemplateLoading = true;
  codeEditor.disabled = true;
  updateControls();
  templateStatus.textContent = `Loading ${LANGUAGE_NAMES[language]} template…`;

  const template = await getTemplate(language);
  activeLanguage = language;
  templateBaseline = template.code;
  codeEditor.value = template.code;
  languageChip.textContent = LANGUAGE_NAMES[language];
  isTemplateLoading = false;
  codeEditor.disabled = false;
  updateControls();
  updateTemplateStatus(template.isFallback);
  clearOutput();
}

function formatDuration(durationMs) {
  if (!Number.isFinite(durationMs)) return 'unknown runtime';
  if (durationMs >= 1_000) return `${(durationMs / 1_000).toFixed(2)} s`;
  return `${Math.round(durationMs)} ms`;
}

function displayResult(result, httpStatus) {
  const compile = result.compile || {};
  const compilerLines = [compile.stdout, compile.stderr].filter(Boolean);
  const compilerText = compilerLines.join('\n');
  const compileSucceeded = compile.success === true;

  compileSection.classList.toggle('is-error', !compileSucceeded);
  compileOutput.classList.toggle('is-error', !compileSucceeded);
  setOutput(
    compileOutput,
    compilerText || (compileSucceeded ? 'Compilation completed successfully.' : 'Compilation failed.'),
    !compilerText && compileSucceeded
  );

  const run = result.run;
  setOutput(programOutput, run?.stdout || 'No program output.', !run?.stdout);
  setOutput(errorOutput, run?.stderr || 'No errors.', !run?.stderr);

  if (typeof result.error === 'string' && result.error) {
    setOutput(errorOutput, result.error);
    setStatus(httpStatus ? `Request failed · HTTP ${httpStatus}` : 'Runner error', 'error');
    return;
  }
  if (httpStatus && (httpStatus < 200 || httpStatus >= 300)) {
    setOutput(errorOutput, `Request failed with HTTP ${httpStatus}.`);
    setStatus(`Request failed · HTTP ${httpStatus}`, 'error');
    return;
  }
  if (!compileSucceeded) {
    setStatus('Compilation failed', 'error');
    return;
  }
  if (!run) {
    setStatus('The runner did not return a program result.', 'error');
    return;
  }
  if (run.timedOut) {
    const seconds = Number.isFinite(run.durationMs) && run.durationMs > 0
      ? Math.round(run.durationMs / 1_000)
      : 5;
    setStatus(`Timed out after ${seconds} s`, 'error');
    return;
  }
  if (run.signal) {
    setStatus(`Crashed: ${run.signal}`, 'error');
    return;
  }

  setStatus(`Exit code: ${run.exitCode} · ${formatDuration(run.durationMs)}`, run.exitCode === 0 ? 'success' : 'error');
}

async function runCode() {
  if (isRunning || isTemplateLoading) return;

  isRunning = true;
  updateControls();
  setStatus('Compiling and running…');
  setOutput(compileOutput, 'Waiting for compiler output…', true);
  setOutput(programOutput, 'Waiting for program output…', true);
  setOutput(errorOutput, 'Waiting for errors…', true);
  compileSection.classList.remove('is-error');
  compileOutput.classList.remove('is-error');

  try {
    const response = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        language: languageSelect.value,
        code: codeEditor.value,
        stdin: stdinInput.value
      })
    });
    const result = await response.json();
    displayResult(result, response.status);
  } catch (error) {
    const message = error instanceof TypeError
      ? 'Could not reach the code runner. Check that the server is running.'
      : 'The runner returned an unreadable response.';
    setOutput(errorOutput, message);
    setStatus('Request failed', 'error');
  } finally {
    isRunning = false;
    updateControls();
  }
}

form.addEventListener('submit', event => {
  event.preventDefault();
  runCode();
});

languageSelect.addEventListener('change', async () => {
  const nextLanguage = languageSelect.value;
  if (nextLanguage === activeLanguage) return;

  if (codeEditor.value !== templateBaseline) {
    const confirmed = window.confirm('Discard your edits and load the new language template?');
    if (!confirmed) {
      languageSelect.value = activeLanguage;
      return;
    }
  }

  await loadLanguageTemplate(nextLanguage);
});

codeEditor.addEventListener('input', () => updateTemplateStatus());

codeEditor.addEventListener('keydown', event => {
  if (event.key === 'Tab') {
    event.preventDefault();
    codeEditor.setRangeText('    ', codeEditor.selectionStart, codeEditor.selectionEnd, 'end');
    codeEditor.dispatchEvent(new Event('input', { bubbles: true }));
  }
});

document.addEventListener('keydown', event => {
  if ((event.ctrlKey || event.metaKey) && event.key === 'Enter') {
    event.preventDefault();
    if (!runButton.disabled) form.requestSubmit();
  }
});

loadLanguageTemplate(activeLanguage);
