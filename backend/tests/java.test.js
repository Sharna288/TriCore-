const assert = require("node:assert/strict");
const test = require("node:test");
const { createServer } = require("../server");
const javaRunner = require("../runners/java");

function javaSource(body) {
  return `public class Main { public static void main(String[] args) throws Exception { ${body} } }`;
}

test("compiles and runs a Java program with UTF-8 output", { timeout: 30_000 }, async () => {
  const result = await javaRunner.run({
    code: javaSource('System.out.print("Hello, 世界");')
  });

  assert.equal(result.error, null);
  assert.equal(result.compile.success, true);
  assert.equal(result.compile.stderr, "");
  assert.equal(result.run.stdout, "Hello, 世界");
  assert.equal(result.run.exitCode, 0);
  assert.equal(result.run.timedOut, false);
  assert.equal(typeof result.run.durationMs, "number");
});

test("passes stdin and closes it at EOF", { timeout: 30_000 }, async () => {
  const result = await javaRunner.run({
    code: javaSource("System.out.print(new String(System.in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));"),
    stdin: "input from caller"
  });

  assert.equal(result.compile.success, true);
  assert.equal(result.run.stdout, "input from caller");
  assert.equal(result.run.exitCode, 0);

  const eofResult = await javaRunner.run({
    code: javaSource("System.out.print(System.in.read());")
  });
  assert.equal(eofResult.compile.success, true);
  assert.equal(eofResult.run.stdout, "-1");
});

test("returns compiler diagnostics for invalid Java source", { timeout: 30_000 }, async () => {
  const result = await javaRunner.run({
    code: "public class Main { this is not Java; }"
  });

  assert.equal(result.error, null);
  assert.equal(result.compile.success, false);
  assert.match(result.compile.stderr, /error:/i);
  assert.doesNotMatch(result.compile.stderr, /java-run-/i);
  assert.equal(result.run, null);
});

test("reports a non-zero Java exit code", { timeout: 30_000 }, async () => {
  const result = await javaRunner.run({
    code: javaSource("System.exit(7);")
  });

  assert.equal(result.compile.success, true);
  assert.equal(result.run.exitCode, 7);
  assert.equal(result.run.signal, null);
});

test("times out an infinite Java program", { timeout: 30_000 }, async () => {
  const result = await javaRunner.run({
    code: javaSource("while (true) { }")
  });

  assert.equal(result.compile.success, true);
  assert.equal(result.run.timedOut, true);
});

test("caps and marks Java program output", { timeout: 30_000 }, async () => {
  const result = await javaRunner.run({
    code: javaSource('while (true) { System.out.print("xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx"); }')
  });

  assert.equal(result.compile.success, true);
  assert.match(result.run.stdout, /\[output truncated\]$/);
  assert.ok(Buffer.byteLength(result.run.stdout, "utf8") <= 64 * 1024);
});

test("API rejects invalid requests using the standard result shape", async t => {
  const server = createServer();
  await new Promise(resolve => server.listen(0, "127.0.0.1", resolve));
  t.after(() => new Promise(resolve => server.close(resolve)));

  const address = server.address();
  const response = await fetch(`http://127.0.0.1:${address.port}/api/run`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ language: "java" })
  });
  const result = await response.json();

  assert.equal(response.status, 400);
  assert.equal(result.language, "java");
  assert.equal(result.compile.success, false);
  assert.equal(result.run, null);
  assert.equal(result.error, "code must be a string.");

  const missingLanguage = await fetch(`http://127.0.0.1:${address.port}/api/run`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({ code: javaSource('System.out.print("missing language");') })
  });
  assert.equal(missingLanguage.status, 400);
  assert.equal((await missingLanguage.json()).error, "language must be a string.");

  const malformedShape = await fetch(`http://127.0.0.1:${address.port}/api/run`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: "null"
  });
  assert.equal(malformedShape.status, 400);
  assert.equal((await malformedShape.json()).error, "Request body must be a JSON object.");

  const validRun = await fetch(`http://127.0.0.1:${address.port}/api/run`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      language: "java",
      code: javaSource('System.out.print("API works");'),
      stdin: ""
    })
  });
  const validResult = await validRun.json();
  assert.equal(validRun.status, 200);
  assert.equal(validResult.language, "java");
  assert.equal(validResult.compile.success, true);
  assert.equal(validResult.run.stdout, "API works");
  assert.equal(validResult.error, null);
});
