const { spawn } = require("node:child_process");
const fs = require("node:fs");
const path = require("node:path");
const { StringDecoder } = require("node:string_decoder");
const config = require("../../config");

let resourceLimitWarningLogged = false;

function minimalEnvironment() {
  const environment = {
    PATH: process.env.PATH || process.env.Path || ""
  };

  for (const key of ["SystemRoot", "WINDIR", "TEMP", "TMP"]) {
    if (process.env[key]) {
      environment[key] = process.env[key];
    }
  }

  return environment;
}

function killProcessTree(child) {
  if (!child.pid) {
    return;
  }

  if (process.platform === "win32") {
    const systemRoot = process.env.SystemRoot || process.env.WINDIR;
    const taskkill = systemRoot
      ? path.join(systemRoot, "System32", "taskkill.exe")
      : "taskkill";
    const killer = spawn(taskkill, ["/PID", String(child.pid), "/T", "/F"], {
      env: minimalEnvironment(),
      shell: false,
      windowsHide: true,
      stdio: "ignore"
    });
    const terminateDirectly = () => child.kill("SIGKILL");
    killer.once("error", terminateDirectly);
    killer.once("close", exitCode => {
      if (exitCode !== 0) {
        terminateDirectly();
      }
    });
    return;
  }

  process.kill(-child.pid, "SIGKILL");
}

function findExecutable(name, searchPath) {
  for (const directory of searchPath.split(path.delimiter)) {
    if (!directory) continue;
    const candidate = path.join(directory, name);
    try {
      fs.accessSync(candidate, fs.constants.X_OK);
      return candidate;
    } catch {
      // Try the next PATH entry.
    }
  }
  return null;
}

function warnResourceLimits(onWarning, message) {
  if (resourceLimitWarningLogged) return;
  resourceLimitWarningLogged = true;
  if (typeof onWarning === "function") onWarning(message);
  else console.warn(`[execute] ${message}`);
}

function outputText(output, maxBytes) {
  const content = Buffer.concat(output.chunks, output.byteLength);
  if (!output.truncated) {
    return content.toString("utf8");
  }

  const marker = Buffer.from("\n[output truncated]", "utf8");
  const prefix = content.subarray(0, Math.max(0, maxBytes - marker.length));
  const decoder = new StringDecoder("utf8");
  return decoder.end(prefix) + marker.toString("utf8");
}

function execute(command, args, options) {
  const {
    cwd,
    timeoutMs,
    maxOutputBytes,
    env = minimalEnvironment(),
    resourceLimits = false,
    onWarning
  } = options;
  const input = options.input ?? options.stdin ?? "";

  let processCommand = command;
  let processArgs = args;
  if (resourceLimits) {
    if (process.platform === "linux") {
      const prlimit = findExecutable("prlimit", env.PATH || "");
      if (prlimit) {
        processCommand = prlimit;
        processArgs = [
          `--cpu=${config.maxCpuSeconds}`,
          `--as=${config.maxMemoryMb * 1024 * 1024}`,
          `--nproc=${config.maxProcesses}`,
          `--fsize=${config.maxFileSizeBytes}`,
          `--core=${config.maxCoreDumpBytes}`,
          command,
          ...args
        ];
      } else {
        warnResourceLimits(onWarning, "prlimit is unavailable; Linux resource limits are not applied.");
      }
    } else {
      warnResourceLimits(onWarning, `prlimit resource limits are unavailable on ${process.platform}; skipping them in development.`);
    }
  }

  return new Promise((resolve, reject) => {
    const startedAt = process.hrtime.bigint();
    let child;
    try {
      child = spawn(processCommand, processArgs, {
        cwd,
        env,
        detached: process.platform !== "win32",
        shell: false,
        windowsHide: true,
        stdio: ["pipe", "pipe", "pipe"]
      });
    } catch (error) {
      reject(error);
      return;
    }

    const stdout = { chunks: [], byteLength: 0, truncated: false };
    const stderr = { chunks: [], byteLength: 0, truncated: false };
    let timedOut = false;
    let outputLimitExceeded = false;
    let processError = null;
    let killError = null;
    let killRequested = false;

    const stopProcess = () => {
      if (killRequested) {
        return;
      }
      killRequested = true;
      try {
        killProcessTree(child);
      } catch (error) {
        if (error.code !== "ESRCH") {
          killError = error;
        }
      }
    };

    const collect = (output, chunk) => {
      const available = Math.max(0, maxOutputBytes - output.byteLength);
      const captured = chunk.subarray(0, available);
      if (captured.length > 0) {
        output.chunks.push(captured);
        output.byteLength += captured.length;
      }
      if (chunk.length > available) {
        output.truncated = true;
        outputLimitExceeded = true;
        stopProcess();
      }
    };

    child.stdout.on("data", chunk => collect(stdout, chunk));
    child.stderr.on("data", chunk => collect(stderr, chunk));
    child.once("error", error => {
      processError = error;
    });
    child.stdin.once("error", error => {
      if (error.code !== "EPIPE") {
        processError = error;
      }
    });

    const timeout = setTimeout(() => {
      timedOut = true;
      stopProcess();
    }, timeoutMs);

    child.once("close", (exitCode, signal) => {
      clearTimeout(timeout);
      resolve({
        stdout: outputText(stdout, maxOutputBytes),
        stderr: outputText(stderr, maxOutputBytes),
        exitCode,
        signal,
        timedOut,
        outputLimitExceeded,
        durationMs: Number(process.hrtime.bigint() - startedAt) / 1_000_000,
        error: processError || killError
      });
    });

    child.stdin.end(input, "utf8");
  });
}

module.exports = { execute };
