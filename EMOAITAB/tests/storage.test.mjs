import test from "node:test";
import assert from "node:assert/strict";

test("malformed proactive history recovers as an empty list", async () => {
  const module = await import("../android/app/src/main/assets/iskra/storage.mjs").catch(() => ({}));
  assert.equal(typeof module.restoreDateHistory, "function", "the app needs safe history recovery");
  assert.deepEqual(module.restoreDateHistory("{"), []);
  assert.deepEqual(module.restoreDateHistory('{"last":"2026-12-05T10:00:00Z"}'), []);
  assert.deepEqual(module.restoreDateHistory("null"), []);
});

test("proactive history drops invalid dates, sorts valid dates, and keeps only the newest entries", async () => {
  const module = await import("../android/app/src/main/assets/iskra/storage.mjs").catch(() => ({}));
  assert.equal(typeof module.restoreDateHistory, "function", "the app needs safe history recovery");
  const restored = module.restoreDateHistory(JSON.stringify([
    "2026-12-04T11:00:00Z",
    "bad-date",
    "2026-12-04T12:00:00Z",
    "2026-12-04T10:00:00Z",
    1764840000000
  ]), 2);
  assert.deepEqual(restored.map(date => date.toISOString()), ["2026-12-04T11:00:00.000Z", "2026-12-04T12:00:00.000Z"]);
});

test("saved news slots retain only valid dated morning and evening markers", async () => {
  const module = await import("../android/app/src/main/assets/iskra/storage.mjs").catch(() => ({}));
  assert.equal(typeof module.restoreNewsSlots, "function", "the app needs safe news-slot recovery");
  assert.deepEqual(module.restoreNewsSlots(JSON.stringify([
    "2026-12-04:morning",
    "2026-13-04:evening",
    "2026-12-04:noon",
    "2026-12-03:evening",
    null
  ])), ["2026-12-04:morning", "2026-12-03:evening"]);
  assert.deepEqual(module.restoreNewsSlots("{}"), []);
});

test("announced news history keeps only recent valid topic records", async () => {
  const module = await import("../android/app/src/main/assets/iskra/storage.mjs");
  assert.equal(typeof module.restoreAnnouncedNews, "function", "automatic commentary needs persistent topic history");
  const restored = module.restoreAnnouncedNews(JSON.stringify([
    { topicKey: "old", announcedAt: "2026-12-03T08:00:00Z" },
    { topicKey: "bad-date", announcedAt: "not-a-date" },
    { topicKey: "newer", announcedAt: "2026-12-05T08:00:00Z" },
    { topicKey: "   ", announcedAt: "2026-12-05T09:00:00Z" },
    { topicKey: "newest", announcedAt: "2026-12-05T10:00:00Z" }
  ]), 2);
  assert.deepEqual(restored, [
    { topicKey: "newer", announcedAt: "2026-12-05T08:00:00.000Z" },
    { topicKey: "newest", announcedAt: "2026-12-05T10:00:00.000Z" }
  ]);
});
