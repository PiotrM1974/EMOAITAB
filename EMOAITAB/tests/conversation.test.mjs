import test from "node:test";
import assert from "node:assert/strict";
globalThis.window = {};
const { Conversation } = await import("../android/app/src/main/assets/iskra/conversation.mjs");
for (const effect of ["weather-sun", "weather-rain", "weather-snow", "news"]) {
  test("AI reaction reaches the face: " + effect, () => {
    const actions = [];
    const conversation = new Conversation({ onAction: (name, args) => actions.push([name, JSON.parse(args)]) });
    conversation.receive({ ok: true, text: "Odpowiedź", expression: "sad", visualEffect: effect });
    assert.equal(actions[0][1].expression, "sad");
    assert.equal(actions[1][1].effect, effect);
    assert.equal(actions[1][1].preserveExpression, true);
    assert.equal(actions[0][1].duration_ms, 8000);
  });
}
test("failed AI response does not trigger a misleading effect", () => {
  const actions = [];
  const conversation = new Conversation({ onAction: (...args) => actions.push(args) });
  conversation.receive({ ok: false, text: "", expression: "happy", visualEffect: "weather-sun" });
  assert.equal(actions.length, 0);
});
