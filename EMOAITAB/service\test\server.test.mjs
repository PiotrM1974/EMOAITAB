import assert from "node:assert/strict";
import { createServer } from "node:http";
import { mkdtemp, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import test from "node:test";
import { createKeyStore } from "../src/key-store.mjs";
import { createPairingManager } from "../src/pairing.mjs";
import { createHandler } from "../src/server.mjs";

test("pairing, key save, status and revoke work without exposing secrets", async () => {
  const dir = await mkdtemp(join(tmpdir(), "emoaitab-server-"));
  const keyStore = createKeyStore({ masterKey: "69".repeat(32), filePath: join(dir, "state.json") });
  const pairing = createPairingManager({
    code: "E5MO-AI7B",
    persistToken: token => keyStore.addDeviceToken(token),
    isTokenAuthorized: token => keyStore.hasDeviceToken(token),
    revokeToken: token => keyStore.revokeDeviceToken(token)
  });
  const server = createServer(createHandler({ pairing, keyStore }));
  await new Promise(resolve => server.listen(0, "127.0.0.1", resolve));
  const base = `http://127.0.0.1:${server.address().port}`;
  const post = (path, body, token) => fetch(base + path, {
    method: "POST",
    headers: { "content-type": "application/json", ...(token ? { authorization: `Bearer ${token}` } : {}) },
    body: JSON.stringify(body)
  });
  try {
    assert.equal((await post("/v1/openai-key", { apiKey: "sk-proj-012345678901234567890" })).status, 401);
    const paired = await post("/v1/pair", { pairingCode: "E5MO-AI7B" });
    assert.equal(paired.status, 201);
    const { deviceToken } = await paired.json();
    assert.ok(deviceToken);

    const status = await fetch(base + "/v1/status", { headers: { authorization: `Bearer ${deviceToken}` } });
    assert.equal(status.status, 200);
    assert.deepEqual(await status.json(), { paired: true, apiConfigured: false });

    const saved = await fetch(base + "/v1/openai-key", {
      method: "PUT",
      headers: { authorization: `Bearer ${deviceToken}`, "content-type": "application/json" },
      body: JSON.stringify({ apiKey: "sk-proj-012345678901234567890" })
    });
    assert.equal(saved.status, 204);
    const configured = await fetch(base + "/v1/status", { headers: { authorization: `Bearer ${deviceToken}` } });
    assert.deepEqual(await configured.json(), { paired: true, apiConfigured: true });

    const deleted = await fetch(base + "/v1/devices/current", { method: "DELETE", headers: { authorization: `Bearer ${deviceToken}` } });
    assert.equal(deleted.status, 204);
    assert.equal((await fetch(base + "/v1/status", { headers: { authorization: `Bearer ${deviceToken}` } })).status, 401);
    assert.equal(JSON.stringify(await keyStore.getOpenAiKey()), "null");
  } finally {
    await new Promise(resolve => server.close(resolve));
    await rm(dir, { recursive: true, force: true });
  }
});

test("HTTP service rejects oversized JSON requests", async () => {
  const dir = await mkdtemp(join(tmpdir(), "emoaitab-server-limit-"));
  const keyStore = createKeyStore({ masterKey: "70".repeat(32), filePath: join(dir, "state.json") });
  const pairing = createPairingManager({ code: "LIMIT-9X2Z" });
  const server = createServer(createHandler({ pairing, keyStore, maxBodyBytes: 64 }));
  await new Promise(resolve => server.listen(0, "127.0.0.1", resolve));
  try {
    const response = await fetch(`http://127.0.0.1:${server.address().port}/v1/pair`, {
      method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify({ pairingCode: "x".repeat(100) })
    });
    assert.equal(response.status, 413);
  } finally {
    await new Promise(resolve => server.close(resolve));
    await rm(dir, { recursive: true, force: true });
  }
});
