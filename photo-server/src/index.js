// Rider Health photo server.
// The app sends: { image: <base64 JPEG>, foods: [[id, name, portion], ...] } with the header x-app-token.
// The server asks Claude which listed dish is in the photo and how many portions, and returns:
// { foodId: "chicken_biryani" | null, portions: 1, sure: true }
// Secrets (set on Cloudflare, not here): ANTHROPIC_API_KEY, APP_TOKEN.

const MAX_IMAGE_BYTES = 1_500_000; // base64 characters; the app sends about 150 KB

export function buildPrompt(foods) {
  const list = foods.map(([id, name, portion]) => `${id} | ${name} | ${portion}`).join("\n");
  return [
    "This photo shows food a delivery rider in the UAE is eating.",
    "Pick the ONE dish from the list below that best matches the main food in the photo,",
    "and estimate how many of the listed portions are in the photo (0.5, 1, 1.5, 2 or 3).",
    'Reply with JSON only, nothing else: {"food_id": "<id from the list>", "portions": 1, "sure": true}',
    'Use "sure": false if you are guessing. If there is no food in the photo, use "food_id": null.',
    "",
    "id | name | portion",
    list,
  ].join("\n");
}

export function readAnswer(text, foods) {
  const match = /\{[\s\S]*\}/.exec(text || "");
  if (!match) return { foodId: null, portions: 1, sure: false };
  let a;
  try { a = JSON.parse(match[0]); } catch { return { foodId: null, portions: 1, sure: false }; }
  const ids = new Set(foods.map((f) => f[0]));
  const foodId = ids.has(a.food_id) ? a.food_id : null;
  const steps = [0.5, 1, 1.5, 2, 3];
  const p = Number(a.portions);
  const portions = Number.isFinite(p) ? steps.reduce((best, s) => (Math.abs(s - p) < Math.abs(best - p) ? s : best), 1) : 1;
  return { foodId, portions, sure: foodId !== null && a.sure !== false };
}

const reply = (body, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json" } });

export default {
  async fetch(request, env) {
    if (request.method !== "POST") return reply({ error: "POST only" }, 405);
    if (!env.APP_TOKEN || request.headers.get("x-app-token") !== env.APP_TOKEN) return reply({ error: "not allowed" }, 401);

    let body;
    try { body = await request.json(); } catch { return reply({ error: "bad request" }, 400); }
    const { image, foods } = body || {};
    if (typeof image !== "string" || image.length > MAX_IMAGE_BYTES || !Array.isArray(foods) || foods.length === 0 || foods.length > 500) {
      return reply({ error: "bad request" }, 400);
    }

    const ai = await fetch("https://api.anthropic.com/v1/messages", {
      method: "POST",
      headers: {
        "x-api-key": env.ANTHROPIC_API_KEY,
        "anthropic-version": "2023-06-01",
        "content-type": "application/json",
      },
      body: JSON.stringify({
        model: env.MODEL || "claude-haiku-5-5",
        max_tokens: 200,
        messages: [{
          role: "user",
          content: [
            { type: "image", source: { type: "base64", media_type: "image/jpeg", data: image } },
            { type: "text", text: buildPrompt(foods) },
          ],
        }],
      }),
    });
    if (!ai.ok) return reply({ error: "ai " + ai.status }, 502);
    const out = await ai.json();
    const text = (out.content || []).filter((c) => c.type === "text").map((c) => c.text).join("");
    return reply(readAnswer(text, foods));
  },
};
