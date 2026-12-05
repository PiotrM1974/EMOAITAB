import { createHash, randomBytes, timingSafeEqual } from "node:crypto";

function normalizedCode(value) {
  return typeof value === "string" ? value.trim().toUpperCase().replace(/[\s-]/g, "") : "";
}

export function createPairingManager({ code, ttlMs = 60_000, maxAttempts = 5, clock = Date.now, random = randomBytes, persistToken, isTokenAuthorized, revokeToken } = {}) {
  const expected = createHash("sha256").update(normalizedCode(code)).digest();
  const expiresAt = clock() + ttlMs;
  let remainingAttempts = maxAttempts;
  let available = Boolean(normalizedCode(code));
  const tokens = new Set();

  return Object.freeze({
    async pair(candidate) {
      if (!available || remainingAttempts <= 0 || clock() >= expiresAt) return null;
      const supplied = createHash("sha256").update(normalizedCode(candidate)).digest();
      if (!timingSafeEqual(expected, supplied)) {
        remainingAttempts--;
        return null;
      }
      available = false;
      const token = random(32).toString("base64url");
      if (typeof persistToken === "function") await persistToken(token);
      else tokens.add(createHash("sha256").update(token).digest("hex"));
      return { deviceToken: token };
    },
    async isAuthorized(token) {
      if (typeof isTokenAuthorized === "function") return Boolean(await isTokenAuthorized(token));
      if (typeof token !== "string") return false;
      return tokens.has(createHash("sha256").update(token).digest("hex"));
    },
    async revoke(token) {
      if (typeof revokeToken === "function") return Boolean(await revokeToken(token));
      if (typeof token !== "string") return false;
      return tokens.delete(createHash("sha256").update(token).digest("hex"));
    }
  });
}
