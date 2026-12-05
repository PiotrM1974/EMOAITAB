import test from "node:test";
import assert from "node:assert/strict";
import { createHome, executeHomeTool } from "../android/app/src/main/assets/iskra/home.mjs";

test("home simulator applies a movie scene and reports unavailable devices", () => {
  const home = createHome();
  assert.equal(home.perform("cinema_scene").ok, true);
  assert.deepEqual(home.getState().hue.brightness, 20);
  home.setOnline("samsung", false);
  const result = home.perform("cinema_scene");
  assert.equal(result.ok, false);
  assert.equal(result.error, "device_offline");
});

test("home simulator rejects invalid values and non-user origins", () => {
  const home = createHome();
  assert.equal(home.perform("hue_set", { room: "salon", brightness: 101 }).error, "invalid_command");
  assert.equal(home.perform("tv_set", { device: "samsung", power: true }, "news").error, "not_allowed");
});

test("Realtime home tools parse arguments, validate them, and deduplicate call IDs", () => {
  const home = createHome();
  assert.equal(executeHomeTool(home, "hue_set", '{"room":"salon","brightness":42}', "call-1").ok, true);
  assert.equal(home.getState().hue.brightness, 42);
  assert.equal(executeHomeTool(home, "hue_set", '{"room":"salon","brightness":42}', "call-1").error, "duplicate_call");
  assert.equal(executeHomeTool(home, "hue_set", '{"room":"salon","brightness":999}', "call-2").error, "invalid_command");
  assert.equal(executeHomeTool(home, "unknown", "{}", "call-3").error, "invalid_command");
});
