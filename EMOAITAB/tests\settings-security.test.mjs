import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";

const root = new URL("../android/app/src/main/", import.meta.url);
const main = new URL("java/pl/emoaitab/app/", root);
const settings = await readFile(new URL("SettingsActivity.kt", main), "utf8");
const secureStore = await readFile(new URL("SecureDeviceStore.kt", main), "utf8");
const manifest = await readFile(new URL("AndroidManifest.xml", root), "utf8");
const html = await readFile(new URL("assets/iskra/index.html", root), "utf8");
const webApp = await readFile(new URL("assets/iskra/app.mjs", root), "utf8");

test("OpenAI key settings send secrets only to a validated TLS endpoint", () => {
  assert.match(settings, /HttpsURLConnection/);
  assert.match(settings, /URI\(value\.trim\(\)\)/);
  assert.match(settings, /https/);
  assert.match(settings, /instanceFollowRedirects\s*=\s*false/);
  assert.doesNotMatch(settings, /android\.util\.Log|println\(/);
});

test("device pairing token is encrypted with an Android Keystore key", () => {
  assert.match(secureStore, /AndroidKeyStore/);
  assert.match(secureStore, /AES\/GCM\/NoPadding/);
  assert.match(secureStore, /MODE_PRIVATE/);
});

test("API key input is masked and cleared after the request", () => {
  assert.match(settings, /TYPE_TEXT_VARIATION_PASSWORD/);
  assert.match(settings, /FLAG_SECURE/);
  assert.match(settings, /apiKeyInput\.setText\(""\)/);
  assert.match(manifest, /android:allowBackup="false"/);
  assert.match(manifest, /android.permission.INTERNET/);
});

test("the WebView opens native settings without containing an API-key field", () => {
  assert.match(html, /id="configure-openai"/);
  assert.match(webApp, /AndroidGateway\?\.openSettings/);
  assert.doesNotMatch(html, /id="(?:api-key|openai-key)"/);
});
