import assert from "node:assert/strict";
import test from "node:test";
import { createPairingManager } from "../src/pairing.mjs";

test("pairing code is short-lived and can be consumed only once", async () => {
  let now = 1000;
  const manager = createPairingManager({ code: "A7K9-P2Q4", clock: () => now, ttlMs: 60_000 });
  const result = await manager.pair("a7k9p2q4");
  assert.ok(result.deviceToken);
  assert.equal(await manager.pair("A7K9-P2Q4"), null);
  assert.equal(await manager.isAuthorized(result.deviceToken), true);
  now += 60_001;
  let expiresAt = now;
  const expired = createPairingManager({ code: "B2M8-H4N6", clock: () => expiresAt, ttlMs: 60_000 });
  expiresAt += 60_001;
  assert.equal(await expired.pair("B2M8-H4N6"), null);
});

test("wrong pairing attempts do not create an authorized device", async () => {
  const manager = createPairingManager({ code: "C1D2-E3F4", maxAttempts: 2 });
  assert.equal(await manager.pair("wrong-code"), null);
  assert.equal(await manager.pair("wrong-code"), null);
  assert.equal(await manager.pair("C1D2-E3F4"), null);
});
