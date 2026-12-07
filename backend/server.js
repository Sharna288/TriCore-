const http = require("node:http");
const { URL } = require("node:url");
const { createRunHandler } = require("./routes/run");

const allowedFrontendOrigins = new Set([
  "http://localhost:3001",
  "http://127.0.0.1:3001"
]);

function createServer() {
  const handleRun = createRunHandler();
  return http.createServer(async (request, response) => {
    const requestUrl = new URL(request.url, "http://localhost");
    const origin = request.headers.origin;
    if (allowedFrontendOrigins.has(origin)) {
      response.setHeader("access-control-allow-origin", origin);
      response.setHeader("access-control-allow-methods", "POST, OPTIONS");
      response.setHeader("access-control-allow-headers", "Content-Type");
      response.setHeader("access-control-max-age", "600");
      response.setHeader("vary", "Origin");
    }

    if (request.method === "OPTIONS" && requestUrl.pathname === "/api/run") {
      if (!allowedFrontendOrigins.has(origin)) {
        response.writeHead(403, { "content-type": "application/json; charset=utf-8" });
        response.end(JSON.stringify({ error: "Origin is not allowed." }));
        return;
      }
      response.writeHead(204);
      response.end();
      return;
    }

    if (request.method === "POST" && requestUrl.pathname === "/api/run") {
      await handleRun(request, response);
      return;
    }

    response.writeHead(404, { "content-type": "application/json; charset=utf-8" });
    response.end(JSON.stringify({ error: "Not found." }));
  });
}

if (require.main === module) {
  const host = process.env.HOST || "127.0.0.1";
  const port = Number.parseInt(process.env.PORT || "3000", 10);
  if (!Number.isInteger(port) || port < 0 || port > 65_535) {
    console.error("PORT must be an integer between 0 and 65535.");
    process.exitCode = 1;
  } else {
    createServer().listen(port, host, () => {
      console.log(`Java runner API listening at http://${host}:${port}`);
    });
  }
}

module.exports = { createServer };
