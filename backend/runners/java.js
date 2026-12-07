const fs = require("node:fs/promises");
const fsSync = require("node:fs");
const os = require("node:os");
const path = require("node:path");
const config = require("../config");
const { execute } = require("./util/execute");

function emptyResponse(error) {
  return {
    language: "java",
    compile: {
      success: false,
      stdout: "",
      stderr: "",
      exitCode: null
    },
    run: null,
    error
  };
}

function resolveTool(name) {
  const suffix = process.platform === "win32" ? ".exe" : "";
  const javaHome = process.env.JAVA_HOME;
  if (javaHome) {
    const candidate = path.join(javaHome, "bin", `${name}${suffix}`);
    if (fsSync.existsSync(candidate) && fsSync.statSync(candidate).isFile()) {
      return candidate;
    }
  }
  return name;
}

function stripTemporaryPath(text, temporaryDirectory) {
  return text.split(temporaryDirectory).join("");
}

function appendDiagnostic(text, diagnostic, maxBytes) {
  const addition = `${text ? "\n" : ""}${diagnostic}`;
  const combined = Buffer.from(text + addition, "utf8");
  if (combined.length <= maxBytes) {
    return combined.toString("utf8");
  }
  const marker = Buffer.from("\n[output truncated]", "utf8");
  return combined.subarray(0, maxBytes - marker.length).toString("utf8")
    + marker.toString("utf8");
}

async function run({ code, stdin = "" }) {
  if (typeof code !== "string" || typeof stdin !== "string") {
    return emptyResponse("code and stdin must be strings.");
  }
  if (Buffer.byteLength(code, "utf8") > config.maxCodeBytes) {
    return emptyResponse("Source code exceeds the 64 KB limit.");
  }
  if (Buffer.byteLength(stdin, "utf8") > config.maxStdinBytes) {
    return emptyResponse("Standard input exceeds the 16 KB limit.");
  }

  let temporaryDirectory;
  let response;
  try {
    temporaryDirectory = await fs.mkdtemp(path.join(os.tmpdir(), "java-run-"));
    const sourcePath = path.join(temporaryDirectory, "Main.java");
    await fs.writeFile(sourcePath, code, { encoding: "utf8", flag: "wx" });

    const compilation = await execute(
      resolveTool("javac"),
      ["-encoding", "UTF-8", "-d", temporaryDirectory, sourcePath],
      {
        cwd: temporaryDirectory,
        timeoutMs: config.compileTimeoutMs,
        maxOutputBytes: config.maxOutputBytes
      }
    );
    if (compilation.error) {
      console.error("Java compilation process failed:", compilation.error);
      response = emptyResponse("Could not start or manage the Java compiler.");
    } else {
      const compileStderr = compilation.timedOut
        ? appendDiagnostic(compilation.stderr, "Compilation timed out.", config.maxOutputBytes)
        : compilation.stderr;
      const compile = {
        success: !compilation.timedOut
          && !compilation.outputLimitExceeded
          && compilation.exitCode === 0,
        stdout: stripTemporaryPath(compilation.stdout, temporaryDirectory),
        stderr: stripTemporaryPath(compileStderr, temporaryDirectory),
        exitCode: compilation.exitCode
      };

      if (!compile.success) {
        response = { language: "java", compile, run: null, error: null };
      } else {
        const execution = await execute(
          resolveTool("java"),
          ["-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
            "-Dstderr.encoding=UTF-8", `-Xmx${config.maxMemoryMb}m`,
            "-cp", temporaryDirectory, "Main"],
          {
            cwd: temporaryDirectory,
            input: stdin,
            timeoutMs: config.runTimeoutMs,
            maxOutputBytes: config.maxOutputBytes
          }
        );

        if (execution.error) {
          console.error("Java program process failed:", execution.error);
          response = emptyResponse("Could not start or manage the Java runtime.");
        } else {
          response = {
            language: "java",
            compile,
            run: {
              stdout: execution.stdout,
              stderr: execution.stderr,
              exitCode: execution.exitCode,
              signal: execution.signal,
              timedOut: execution.timedOut,
              durationMs: execution.durationMs
            },
            error: null
          };
        }
      }
    }
  } catch (error) {
    console.error("Java runner failed:", error);
    response = emptyResponse("Java runner failed while preparing or cleaning up the source.");
  } finally {
    if (temporaryDirectory) {
      try {
        await fs.rm(temporaryDirectory, {
          recursive: true,
          force: true,
          maxRetries: 3,
          retryDelay: 100
        });
      } catch (error) {
        console.error("Java runner temporary directory cleanup failed:", error);
        response = emptyResponse("Java runner could not clean up its temporary files.");
      }
    }
  }

  return response;
}

module.exports = { language: "java", run };
