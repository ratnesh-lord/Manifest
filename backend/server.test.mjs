import test from "node:test";
import assert from "node:assert/strict";
import { createHandler } from "./server.mjs";

const env = { GEMINI_API_KEY: "test-key", GEMINI_MODEL: "test-model", PER_IP_DAILY: "2" };
const ok = async () => ({ ok: true, json: async () => ({ candidates: [{ content: { parts: [{ text: "Hello" }] } }] }) });
const request = (body) => ({ method: "POST", url: "/coach", ip: "1.1.1.1", body: JSON.stringify(body) });
const valid = { messages: [{ role: "user", text: "hi" }] };

test("returns the model reply and sends the key in a header", async () => {
  let seen;
  const handle = createHandler({ env, fetchImpl: async (url, init) => { seen = { url, init }; return ok(); } });
  assert.deepEqual(await handle(request(valid)), [200, { reply: "Hello" }]);
  assert.equal(seen.init.headers["x-goog-api-key"], "test-key");
  assert.ok(!seen.url.includes("test-key"));
});

test("rejects bad input", async () => {
  const handle = createHandler({ env, fetchImpl: ok });
  assert.equal((await handle(request({ messages: [] })))[0], 400);
  assert.equal((await handle({ ...request(valid), body: "{" }))[0], 400);
});

test("limits daily use per address", async () => {
  const handle = createHandler({ env, fetchImpl: ok });
  await handle(request(valid));
  await handle(request(valid));
  assert.equal((await handle(request(valid)))[0], 429);
});

test("hides upstream errors", async () => {
  const handle = createHandler({ env, fetchImpl: async () => { throw new Error("secret detail"); } });
  assert.deepEqual(await handle(request(valid)), [502, { error: "model unreachable" }]);
});
