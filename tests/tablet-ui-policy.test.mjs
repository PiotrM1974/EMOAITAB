import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";

const root = new URL("../android/app/src/main/assets/iskra/", import.meta.url);
const html = await readFile(new URL("index.html", root), "utf8");
const app = await readFile(new URL("app.mjs", root), "utf8");
const conversation = await readFile(new URL("conversation.mjs", root), "utf8");
const manifest = await readFile(new URL("../../AndroidManifest.xml", root), "utf8");
const activity = await readFile(new URL("../../java/pl/emoaitab/app/MainActivity.kt", root), "utf8");

test("tablet UI has no button or keyboard shortcut that starts voice", () => {
  assert.doesNotMatch(html, /talk-button|Przytrzymaj, żeby mówić|przytrzymaj, aby mówić/i);
  assert.doesNotMatch(app, /startTurn\(|event\.code\s*!==?\s*["']Space|talk-button/);
});

test("object analysis has a separate explicit action", () => {
  assert.match(html, /id=["']object-view["']/);
  assert.match(app, /confirmObjectView/);
});

test("WebView does not open the microphone or call the simulator API", async () => {
  assert.doesNotMatch(`${app}\n${conversation}`, /getUserMedia|\/api\/(?:status|contract|weather|news)/);
  assert.match(conversation, /Samodzielne wypowiedzi są wyłączone/);
});

test("Android web content blocks cleartext traffic and local file access", () => {
  assert.match(manifest, /usesCleartextTraffic="false"/);
  assert.match(activity, /allowFileAccess = false/);
});

test("copied ISKRA app only queries elements that exist in its tablet page", () => {
  const ids = new Set([...html.matchAll(/\bid="([^"]+)"/g)].map(match => match[1]));
  const requested = [...app.matchAll(/\$\("#([^" ]+)"\)/g)].map(match => match[1]);
  assert.deepEqual([...new Set(requested.filter(id => !ids.has(id)))], []);
});
