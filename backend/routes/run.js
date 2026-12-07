const config = require("../config");
const runners = require("../runners");

function responseShape(language, error) {
  return {
    language,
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

function sendJson(response, statusCode, body) {
  response.writeHead(statusCode, {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store"
  });
  response.end(JSON.stringify(body));
}

async function readJsonBody(request) {
  const chunks = [];
  let bytes = 0;
  for await (const chunk of request) {
    bytes += chunk.length;
    if (bytes > config.maxRequestBytes) {
      const error = new Error("Request body exceeds the 100 KB limit.");
      error.statusCode = 413;
      throw error;
    }
    chunks.push(chunk);
  }

  try {
    return JSON.parse(Buffer.concat(chunks).toString("utf8"));
  } catch {
    const error = new Error("Request body must be valid JSON.");
    error.statusCode = 400;
    throw error;
  }
}

function createRunHandler() {
  let activeRuns = 0;
  const rateLimits = new Map();

  function allowRun(ipAddress) {
    const now = Date.now();
    let bucket = rateLimits.get(ipAddress);
    if (!bucket || now - bucket.windowStartedAt >= config.rateLimitWindowMs) {
      if (!bucket && rateLimits.size >= config.maxRateLimitBuckets) {
        for (const [ip, candidate] of rateLimits) {
          if (now - candidate.windowStartedAt >= config.rateLimitWindowMs) {
            rateLimits.delete(ip);
          }
        }
        if (rateLimits.size >= config.maxRateLimitBuckets) return false;
      }
      rateLimits.set(ipAddress, { windowStartedAt: now, count: 1 });
      return true;
    }
    if (bucket.count >= config.maxRunsPerMinute) return false;
    bucket.count += 1;
    return true;
  }

  return async function handleRun(request, response) {
    let body;
    try {
      const contentType = request.headers["content-type"] || "";
      if (!/^application\/json(?:\s*;|$)/i.test(contentType)) {
        sendJson(response, 400, responseShape("c", "Content-Type must be application/json."));
        return;
      }
      body = await readJsonBody(request);
    } catch (error) {
      sendJson(response, error.statusCode || 400, responseShape("c", error.message));
      return;
    }

    if (!body || typeof body !== "object" || Array.isArray(body)) {
      sendJson(response, 400, responseShape("java", "Request body must be a JSON object."));
      return;
    }

    if (typeof body.language !== "string") {
      sendJson(response, 400, responseShape("java", "language must be a string."));
      return;
    }

    const language = body.language;
    if (!Object.hasOwn(runners, language)) {
      sendJson(response, 400, responseShape(language, "Unsupported language."));
      return;
    }
    const runner = runners[language];
    if (typeof body.code !== "string") {
      sendJson(response, 400, responseShape(language, "code must be a string."));
      return;
    }
    const stdin = body.stdin === undefined ? "" : body.stdin;
    if (typeof stdin !== "string") {
      sendJson(response, 400, responseShape(language, "stdin must be a string."));
      return;
    }
    if (Buffer.byteLength(body.code, "utf8") > config.maxCodeBytes) {
      const limitKb = config.maxCodeBytes / 1024;
      sendJson(response, 400, responseShape(language, `Source code exceeds the ${limitKb} KB limit.`));
      return;
    }
    if (Buffer.byteLength(stdin, "utf8") > config.maxStdinBytes) {
      const limitKb = config.maxStdinBytes / 1024;
      sendJson(response, 400, responseShape(language, `Standard input exceeds the ${limitKb} KB limit.`));
      return;
    }
    if (!allowRun(request.socket.remoteAddress || "unknown")) {
      sendJson(response, 429, responseShape(language, "Run limit reached; try again in a minute."));
      return;
    }
    if (activeRuns >= config.maxConcurrentRuns) {
      sendJson(response, 429, responseShape(language, "Too many active runs; try again shortly."));
      return;
    }

    activeRuns += 1;
    try {
      const result = await runner.run({ code: body.code, stdin });
      sendJson(response, result.error ? 500 : 200, result);
    } catch (error) {
      console.error("Run API request failed:", error);
      sendJson(response, 500, responseShape(language, "Internal runner error."));
    } finally {
      activeRuns -= 1;
    }
  };
}

module.exports = { createRunHandler };
