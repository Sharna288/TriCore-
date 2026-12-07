const http = require("node:http");
const { URL } = require("node:url");
const { createRunHandler } = require("./routes/run");

function createServer() {
  const handleRun = createRunHandler();
  return http.createServer(async (request, response) => {
    const requestUrl = new URL(request.url, "http://localhost");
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
