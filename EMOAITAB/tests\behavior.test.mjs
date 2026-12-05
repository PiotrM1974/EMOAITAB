import test from "node:test";
import assert from "node:assert/strict";
import { dueNewsSlot, inQuietHours, maySpeakUnprompted } from "../android/app/src/main/assets/iskra/behavior.mjs";

const settings = { timezone: "Europe/Warsaw", quietHours: { start: "22:00", end: "08:00" }, maxUnpromptedPerDay: 3, minimumUnpromptedIntervalMinutes: 45 };

test("spontaneous speech is blocked during Warsaw quiet hours", () => {
  assert.equal(inQuietHours(new Date("2026-12-04T22:00:00+01:00")), true);
  assert.equal(inQuietHours(new Date("2026-12-04T08:00:00+01:00")), false);
});

test("spontaneous speech respects enablement, daily count, and cooldown", () => {
  const now = new Date("2026-12-04T12:00:00+01:00");
  const canSpeak = overrides => maySpeakUnprompted({ now, history: [], muted: false, enabled: true, connected: true, talking: false, settings, ...overrides });
  assert.equal(canSpeak({}), true);
  assert.equal(canSpeak({ enabled: false }), false);
  assert.equal(canSpeak({ history: [new Date("2026-12-04T11:30:00+01:00")] }), false);
  assert.equal(canSpeak({ history: [new Date("2026-12-04T10:00:00+01:00"), new Date("2026-12-04T10:50:00+01:00"), new Date("2026-12-04T11:40:00+01:00")] }), false);
});

test("spontaneous speech observes the exact cooldown boundary", () => {
  const now = new Date("2026-12-04T12:00:00+01:00");
  const canSpeak = timestamp => maySpeakUnprompted({ now, history: [new Date(timestamp)], muted: false, enabled: true, connected: true, talking: false, settings });
  assert.equal(canSpeak("2026-12-04T11:15:00+01:00"), true);
  assert.equal(canSpeak("2026-12-04T11:15:01+01:00"), false);
});

test("a new Warsaw day clears yesterday's spontaneous speech count after a long pause", () => {
  const now = new Date("2026-12-05T08:15:00+01:00");
  const yesterday = ["2026-12-04T10:00:00+01:00", "2026-12-04T11:00:00+01:00", "2026-12-04T12:00:00+01:00"].map(value => new Date(value));
  assert.equal(maySpeakUnprompted({ now, history: yesterday, muted: false, enabled: true, connected: true, talking: false, settings }), true);
});

test("spontaneous speech ignores invalid history dates and uses the latest valid timestamp", () => {
  const now = new Date("2026-12-04T12:00:00+01:00");
  const args = { now, muted: false, enabled: true, connected: true, talking: false, settings };
  assert.equal(maySpeakUnprompted({ ...args, history: [new Date("invalid")] }), true);
  assert.equal(maySpeakUnprompted({ ...args, history: [new Date("2026-12-04T11:40:00+01:00"), new Date("2026-12-04T11:00:00+01:00")] }), false);
});

test("automatic news refresh returns one due Warsaw slot at a time", () => {
  assert.equal(dueNewsSlot(new Date("2026-12-04T09:00:00+01:00"), []), null);
  assert.equal(dueNewsSlot(new Date("2026-12-04T11:00:00+01:00"), []), "2026-12-04:morning");
  assert.equal(dueNewsSlot(new Date("2026-12-04T19:00:00+01:00"), ["2026-12-04:morning"]), "2026-12-04:evening");
  assert.equal(dueNewsSlot(new Date("2026-12-04T19:00:00+01:00"), ["2026-12-04:morning", "2026-12-04:evening"]), null);
});
