import assert from "node:assert/strict";
import { mkdtemp, readFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import test from "node:test";
import { createKeyStore } from "../src/key-store.mjs";

const masterKey = "68".repeat(32);
const apiKey = "sk-proj-unit-test-secret-that-must-not-be-written-plain";

test("OpenAI key is stored encrypted and can be retrieved by the service", async () => {
  const dir = await mkdtemp(join(tmpdir(), "emoaitab-key-store-"));
  try {
    const path = join(dir, "state.json");
    const store = createKeyStore({ masterKey, filePath: path });
    await store.setOpenAiKey(apiKey);
    assert.equal(await store.getOpenAiKey(), apiKey);
    const file = await readFile(path, "utf8");
    assert.doesNotMatch(file, new RegExp(apiKey));
    assert.match(file, /ciphertext/);
  } finally { await rm(dir, { recursive: true, force: true }); }
});

test("OpenAI key validation and deletion do not expose stored values", async () => {
  const dir = await mkdtemp(join(tmpdir(), "emoaitab-key-store-"));
  try {
    const store = createKeyStore({ masterKey, filePath: join(dir, "state.json") });
    await assert.rejects(store.setOpenAiKey("not-a-key"), /invalid/i);
    await store.setOpenAiKey(apiKey);
    await store.deleteOpenAiKey();
    assert.equal(await store.getOpenAiKey(), null);
  } finally { await rm(dir, { recursive: true, force: true }); }
});
