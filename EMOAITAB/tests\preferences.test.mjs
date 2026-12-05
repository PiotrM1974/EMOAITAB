import test from "node:test";
import assert from "node:assert/strict";

const defaults = {
  timezone: "Europe/Warsaw",
  quietHours: { start: "22:00", end: "08:00" },
  maxUnpromptedPerDay: 3,
  minimumUnpromptedIntervalMinutes: 45,
  newsRefreshesPerDay: 2,
  newsExpiryHours: 12,
  captionEnabled: true,
  chattiness: 2,
  proactiveEnabled: true
};

test("malformed or non-object saved preferences recover to defaults", async () => {
  const module = await import("../android/app/src/main/assets/iskra/preferences.mjs").catch(() => ({}));
  assert.equal(typeof module.restoreSettings, "function", "the application needs a preference recovery function");
  for (const raw of ["{", "null", "[1,2]", "false"]) {
    assert.deepEqual(module.restoreSettings(raw, defaults), defaults, `bad saved value ${JSON.stringify(raw)} must not break startup`);
  }
});

test("valid saved preferences are restored without changing defaults", async () => {
  const module = await import("../android/app/src/main/assets/iskra/preferences.mjs").catch(() => ({}));
  assert.equal(typeof module.restoreSettings, "function", "the application needs a preference recovery function");
  assert.deepEqual(module.restoreSettings(JSON.stringify({ timezone: "Europe/London", quietHours: { start: "23:15", end: "07:30" }, chattiness: 1, captionEnabled: false }), defaults), {
    ...defaults,
    timezone: "Europe/London",
    quietHours: { start: "23:15", end: "07:30" },
    chattiness: 1,
    captionEnabled: false
  });
});

test("invalid saved settings fall back field by field to safe defaults", async () => {
  const module = await import("../android/app/src/main/assets/iskra/preferences.mjs").catch(() => ({}));
  assert.equal(typeof module.restoreSettings, "function", "the application needs a preference recovery function");
  const restored = module.restoreSettings(JSON.stringify({
    timezone: "Mars/Olympus",
    quietHours: { start: "25:61", end: "eight" },
    maxUnpromptedPerDay: 999,
    minimumUnpromptedIntervalMinutes: 0,
    newsRefreshesPerDay: "often",
    newsExpiryHours: -1,
    captionEnabled: "yes",
    chattiness: 7,
    proactiveEnabled: null
  }), defaults);
  assert.deepEqual(restored, defaults);
});

test("invalid nested saved preferences do not overwrite valid sibling preferences", async () => {
  const module = await import("../android/app/src/main/assets/iskra/preferences.mjs").catch(() => ({}));
  assert.equal(typeof module.restoreSettings, "function", "the application needs a preference recovery function");
  const restored = module.restoreSettings(JSON.stringify({ timezone: "Europe/London", quietHours: [], chattiness: 0 }), defaults);
  assert.equal(restored.timezone, "Europe/London");
  assert.deepEqual(restored.quietHours, defaults.quietHours);
  assert.equal(restored.chattiness, 0);
});
