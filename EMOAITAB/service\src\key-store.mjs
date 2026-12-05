import { createCipheriv, createDecipheriv, createHash, randomBytes } from "node:crypto";
import { chmod, mkdir, readFile, rename, rm, writeFile } from "node:fs/promises";
import { dirname } from "node:path";

const VERSION = 1;
const ENCRYPTION = "aes-256-gcm";
const KEY_PATTERN = /^sk-[A-Za-z0-9._-]{20,509}$/;

/** Encrypted file store for one owner's API key and hashed device bearer tokens. */
export function createKeyStore({ masterKey, filePath, random = randomBytes }) {
  if (typeof filePath !== "string" || !filePath) throw new TypeError("filePath is required");
  const key = Buffer.isBuffer(masterKey) ? Buffer.from(masterKey) : Buffer.from(String(masterKey ?? ""), "hex");
  if (key.length !== 32) throw new TypeError("masterKey must be 32 bytes of hex or a 32-byte buffer");
  let writeQueue = Promise.resolve();

  function hashToken(token) {
    if (typeof token !== "string" || token.length < 24 || token.length > 512) return null;
    return createHash("sha256").update(token).digest("hex");
  }

  async function readState() {
    try {
      const state = JSON.parse(await readFile(filePath, "utf8"));
      if (state.version !== VERSION || !Array.isArray(state.deviceTokenHashes)) throw new Error("invalid state");
      return state;
    } catch (error) {
      if (error.code === "ENOENT") return { version: VERSION, deviceTokenHashes: [], encryptedOpenAiKey: null };
      throw new Error("Encrypted key store is unreadable", { cause: error });
    }
  }

  async function writeState(state) {
    await mkdir(dirname(filePath), { recursive: true });
    const temporary = `${filePath}.tmp-${random(8).toString("hex")}`;
    try {
      await writeFile(temporary, JSON.stringify(state), { encoding: "utf8", mode: 0o600, flag: "wx" });
      await rename(temporary, filePath);
      await chmod(filePath, 0o600).catch(() => {});
    } finally {
      await rm(temporary, { force: true }).catch(() => {});
    }
  }

  async function update(mutator) {
    const operation = writeQueue.then(async () => {
      const state = await readState();
      const result = await mutator(state);
      await writeState(state);
      return result;
    });
    writeQueue = operation.catch(() => {});
    return operation;
  }

  function encrypt(plainText) {
    const iv = random(12);
    const cipher = createCipheriv(ENCRYPTION, key, iv);
    const ciphertext = Buffer.concat([cipher.update(plainText, "utf8"), cipher.final()]);
    return { algorithm: ENCRYPTION, iv: iv.toString("base64"), tag: cipher.getAuthTag().toString("base64"), ciphertext: ciphertext.toString("base64") };
  }

  function decrypt(record) {
    if (!record || record.algorithm !== ENCRYPTION) throw new Error("Encrypted key record is invalid");
    const decipher = createDecipheriv(ENCRYPTION, key, Buffer.from(record.iv, "base64"));
    decipher.setAuthTag(Buffer.from(record.tag, "base64"));
    return Buffer.concat([decipher.update(Buffer.from(record.ciphertext, "base64")), decipher.final()]).toString("utf8");
  }

  return Object.freeze({
    async setOpenAiKey(apiKey) {
      if (typeof apiKey !== "string" || !KEY_PATTERN.test(apiKey)) throw new TypeError("Invalid OpenAI API key");
      return update(state => { state.encryptedOpenAiKey = encrypt(apiKey); });
    },
    async getOpenAiKey() {
      await writeQueue;
      const state = await readState();
      return state.encryptedOpenAiKey ? decrypt(state.encryptedOpenAiKey) : null;
    },
    async deleteOpenAiKey() { return update(state => { state.encryptedOpenAiKey = null; }); },
    async addDeviceToken(token) {
      const digest = hashToken(token);
      if (!digest) throw new TypeError("Invalid device token");
      return update(state => {
        if (!state.deviceTokenHashes.includes(digest)) state.deviceTokenHashes.push(digest);
      });
    },
    async hasDeviceToken(token) {
      const digest = hashToken(token);
      if (!digest) return false;
      await writeQueue;
      const state = await readState();
      return state.deviceTokenHashes.includes(digest);
    },
    async revokeDeviceToken(token) {
      const digest = hashToken(token);
      if (!digest) return false;
      return update(state => {
        const index = state.deviceTokenHashes.indexOf(digest);
        if (index < 0) return false;
        state.deviceTokenHashes.splice(index, 1);
        return true;
      });
    }
  });
}
