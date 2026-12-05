import test from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { effectForEvent, isVisualEffect, weatherEffectForCondition } from "../android/app/src/main/assets/iskra/effects.mjs";

test("visual situations map to a bounded expressive effect", () => {
  assert.equal(effectForEvent("tap"), "flower");
  assert.equal(effectForEvent("joke"), "laugh");
  assert.equal(effectForEvent("explanation"), "professor");
  assert.equal(effectForEvent("mail-check"), "mail");
  assert.equal(effectForEvent("weather-sunny"), "weather-sun");
  assert.equal(effectForEvent("weather-cloudy"), "weather-clouds");
  assert.equal(effectForEvent("weather-rain"), "weather-rain");
  assert.equal(effectForEvent("weather-wind"), "weather-wind");
  assert.equal(effectForEvent("weather-storm"), "weather-storm");
  assert.equal(effectForEvent("weather-snow"), "weather-snow");
  assert.equal(effectForEvent("music"), "music");
  assert.equal(effectForEvent("news"), "news");
  assert.equal(effectForEvent("sleep"), "sleep");
  assert.equal(effectForEvent("wake"), "wake");
  assert.equal(effectForEvent("celebration"), "celebrate");
  assert.equal(effectForEvent("strong-shake"), "stars");
  assert.equal(effectForEvent("unknown"), null);
});

test("AI visual-effect allowlist excludes arbitrary markup and unknown commands", () => {
  assert.equal(isVisualEffect("laugh"), true);
  assert.equal(isVisualEffect("professor"), true);
  assert.equal(isVisualEffect("mail"), true);
  assert.equal(isVisualEffect("weather-rain"), true);
  assert.equal(isVisualEffect("stars"), true);
  assert.equal(isVisualEffect("<svg/onload=alert(1)>"), false);
  assert.equal(isVisualEffect("dance-the-robot"), false);
  assert.equal(isVisualEffect(null), false);
});

test("weather conditions map to distinct full-screen visual effects", () => {
  assert.equal(weatherEffectForCondition("sunny"), "weather-sun");
  assert.equal(weatherEffectForCondition("cloudy"), "weather-clouds");
  assert.equal(weatherEffectForCondition("rain"), "weather-rain");
  assert.equal(weatherEffectForCondition("windy"), "weather-wind");
  assert.equal(weatherEffectForCondition("storm"), "weather-storm");
  assert.equal(weatherEffectForCondition("snow"), "weather-snow");
  assert.equal(weatherEffectForCondition("mixed"), "weather-mixed");
  assert.equal(weatherEffectForCondition("unknown"), null);
});

test("every allowlisted effect makes its matching screen art visible", async () => {
  const css = await readFile(new URL("../android/app/src/main/assets/iskra/emo.css", import.meta.url), "utf8");
  const effects = ["flower", "laugh", "music", "news", "sleep", "wake", "celebrate", "stars", "professor", "mail", "weather-sun", "weather-clouds", "weather-rain", "weather-wind", "weather-storm", "weather-snow", "weather-mixed"];
  const rules = [...css.matchAll(/([^{}]+)\{([^{}]*)\}/g)].map(([, selectors, declarations]) => ({ selectors, declarations }));

  for (const effect of effects) {
    const selector = `.face-frame[data-effect="${effect}"] [data-effect-art="${effect}"]`;
    const rule = rules.find(candidate => candidate.selectors.split(",").some(value => value.trim() === selector));
    assert.ok(rule, `missing visibility selector for ${effect}`);
    assert.match(rule.declarations, /display:\s*block\s*;/, `art for ${effect} stays hidden`);
  }
});
