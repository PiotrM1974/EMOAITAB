import { randomBytes } from "node:crypto";
import { readFile } from "node:fs/promises";
import { createServer } from "node:https";
import { createKeyStore } from "./key-store.mjs";
import { createPairingManager } from "./pairing.mjs";
import { createResponsesClient } from "./responses.mjs";
import { createHandler } from "./server.mjs";

const required = ["EMOAITAB_TLS_CERT", "EMOAITAB_TLS_KEY", "EMOAITAB_DATA_FILE", "EMOAITAB_MASTER_KEY_HEX", "EMOAITAB_PAIRING_CODE"];
for (const name of required) if (!process.env[name]) throw new Error(`Missing required environment variable: ${name}`);
if (!/^[\da-fA-F]{64}$/.test(process.env.EMOAITAB_MASTER_KEY_HEX)) throw new Error("EMOAITAB_MASTER_KEY_HEX must contain exactly 64 hexadecimal characters");
if (!/^[A-Za-z0-9-]{8,32}$/.test(process.env.EMOAITAB_PAIRING_CODE)) throw new Error("EMOAITAB_PAIRING_CODE must contain 8–32 letters, digits or hyphens");

const keyStore = createKeyStore({ masterKey: process.env.EMOAITAB_MASTER_KEY_HEX, filePath: process.env.EMOAITAB_DATA_FILE });
const pairing = createPairingManager({
  code: process.env.EMOAITAB_PAIRING_CODE,
  persistToken: token => keyStore.addDeviceToken(token),
  isTokenAuthorized: token => keyStore.hasDeviceToken(token),
  revokeToken: token => keyStore.revokeDeviceToken(token)
});
const server = createServer({
  cert: await readFile(process.env.EMOAITAB_TLS_CERT),
  key: await readFile(process.env.EMOAITAB_TLS_KEY),
  minVersion: "TLSv1.2"
}, createHandler({ pairing, keyStore, ask: createResponsesClient({ keyStore, model: process.env.EMOAITAB_OPENAI_MODEL ?? "gpt-6.2-astra" }) }));

const port = Number(process.env.EMOAITAB_PORT ?? "8443");
if (!Number.isInteger(port) || port < 1 || port > 65535) throw new Error("EMOAITAB_PORT must be a valid TCP port");
server.listen(port, process.env.EMOAITAB_HOST ?? "0.0.0.0", () => {
  // Deliberately omit pairing code, file paths and credentials from logs.
  process.stdout.write(`EMOAITAB private service listening with TLS on port ${port}\n`);
});
for (const signal of ["SIGINT", "SIGTERM"]) process.on(signal, () => server.close(() => process.exit(0)));
