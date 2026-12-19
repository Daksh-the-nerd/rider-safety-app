import { test } from "node:test";
import assert from "node:assert/strict";
import worker, { readAnswer, buildPrompt } from "../src/index.js";

const foods = [["chicken_biryani", "Chicken biryani", "1 plate (350 g)"], ["roti", "Roti / chapati", "1 roti (40 g)"]];
const env = { APP_TOKEN: "t", ANTHROPIC_API_KEY: "k", MODEL: "m" };
const post = (body, token = "t") => new Request("https://x/", { method: "POST", headers: { "x-app-token": token }, body: JSON.stringify(body) });

test("reads Claude's answer", () => {
  assert.deepEqual(readAnswer('{"food_id":"roti","portions":2.2,"sure":true}', foods), { foodId: "roti", portions: 2, sure: true });
  assert.deepEqual(readAnswer('Here: {"food_id":"pizza","portions":1}', foods), { foodId: null, portions: 1, sure: false });
  assert.deepEqual(readAnswer("no json", foods), { foodId: null, portions: 1, sure: false });
});

test("prompt lists every dish", () => {
  const p = buildPrompt(foods);
  assert.ok(p.includes("chicken_biryani | Chicken biryani | 1 plate (350 g)"));
});

test("refuses without the app token", async () => {
  const r = await worker.fetch(post({ image: "x", foods }, "wrong"), env);
  assert.equal(r.status, 401);
});

test("asks Claude with the photo and returns the dish", async () => {
  let sent;
  globalThis.fetch = async (url, init) => {
    sent = { url, headers: init.headers, body: JSON.parse(init.body) };
    return new Response(JSON.stringify({ content: [{ type: "text", text: '{"food_id":"chicken_biryani","portions":1,"sure":true}' }] }));
  };
  const r = await worker.fetch(post({ image: "aGVsbG8=", foods }), env);
  assert.equal(r.status, 200);
  assert.deepEqual(await r.json(), { foodId: "chicken_biryani", portions: 1, sure: true });
  assert.equal(sent.url, "https://api.anthropic.com/v1/messages");
  assert.equal(sent.headers["x-api-key"], "k");
  assert.equal(sent.body.model, "m");
  assert.equal(sent.body.messages[0].content[0].source.data, "aGVsbG8=");
});
