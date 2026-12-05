const DEFAULT_BODY_LIMIT = 2_500_000;

export function createHandler({ pairing, keyStore, ask = null, maxBodyBytes = DEFAULT_BODY_LIMIT }) {
  if (!pairing || !keyStore) throw new TypeError("pairing and keyStore are required");

  return async function handle(request, response) {
    response.setHeader("Cache-Control", "no-store");
    response.setHeader("X-Content-Type-Options", "nosniff");
    response.setHeader("Referrer-Policy", "no-referrer");
    response.setHeader("Content-Security-Policy", "default-src 'none'");
    const url = new URL(request.url ?? "/", "https://emoaitab.invalid");
    const path = url.pathname;

    try {
      if (request.method === "POST" && path === "/v1/pair") {
        const body = await readJson(request, maxBodyBytes);
        const result = await pairing.pair(body.pairingCode);
        if (!result) return sendJson(response, 401, { error: "pairing_failed" });
        return sendJson(response, 201, result);
      }

      const token = bearerToken(request.headers.authorization);
      if (!token || !(await pairing.isAuthorized(token))) return sendJson(response, 401, { error: "unauthorized" });

      if (request.method === "GET" && path === "/v1/status") {
        return sendJson(response, 200, { paired: true, apiConfigured: Boolean(await keyStore.getOpenAiKey()) });
      }
      if (request.method === "PUT" && path === "/v1/openai-key") {
        const body = await readJson(request, maxBodyBytes);
        try { await keyStore.setOpenAiKey(body.apiKey); }
        catch { return sendJson(response, 400, { error: "invalid_api_key" }); }
        response.writeHead(204);
        return response.end();
      }
      if (request.method === "DELETE" && path === "/v1/openai-key") {
        await keyStore.deleteOpenAiKey();
        response.writeHead(204);
        return response.end();
      }
      if (request.method === "DELETE" && path === "/v1/devices/current") {
        await pairing.revoke(token);
        await keyStore.deleteOpenAiKey();
        response.writeHead(204);
        return response.end();
      }
      if (request.method === "POST" && path === "/v1/ask") {
        if (typeof ask !== "function") return sendJson(response, 503, { error: "ai_unavailable" });
        const body = await readJson(request, maxBodyBytes);
        if (typeof body.text !== "string" || body.text.trim().length < 1 || body.text.length > 1000) throw httpError(400);
        const purpose = body.purpose;
        const hasImage = body.imageDataUrl !== undefined && body.imageDataUrl !== null;
        if (!["typed_question", "object_question", "resident_greeting"].includes(purpose)) throw httpError(400);
        if ((purpose === "object_question") !== hasImage) throw httpError(400);
        if (purpose === "resident_greeting" && (typeof body.personName !== "string" || !body.personName.trim() || body.personName.trim().length > 80 || typeof body.quietHours !== "boolean" || hasImage)) throw httpError(400);
        if (hasImage && (typeof body.imageDataUrl !== "string" || body.imageDataUrl.length > 2_000_000 || !/^data:image\/(?:jpeg|png|webp);base64,[A-Za-z0-9+/]+={0,2}$/.test(body.imageDataUrl))) throw httpError(400);
        try {
          const answer = await ask({ text: body.text.trim(), imageDataUrl: hasImage ? body.imageDataUrl : null, purpose, quietHours: purpose === "resident_greeting" && body.quietHours === true });
          if (!answer || typeof answer.text !== "string" || typeof answer.expression !== "string" || typeof answer.visualEffect !== "string") throw new Error("invalid AI response");
          return sendJson(response, 200, answer);
        } catch (error) {
          const code = error?.publicCode;
          if (code === "ai_not_configured") return sendJson(response, 503, { error: code });
          if (code === "ai_rate_limited") return sendJson(response, 429, { error: code });
          return sendJson(response, 502, { error: "ai_unavailable" });
        }
      }
      return sendJson(response, 404, { error: "not_found" });
    } catch (error) {
      const status = error?.statusCode ?? 400;
      if (status >= 500) return sendJson(response, 500, { error: "service_error" });
      return sendJson(response, status, { error: status === 413 ? "request_too_large" : "invalid_request" });
    }
  };
}

function bearerToken(value) {
  if (typeof value !== "string") return null;
  const match = /^Bearer ([A-Za-z0-9_-]{32,512})$/.exec(value);
  return match?.[1] ?? null;
}

function readJson(request, limit) {
  const contentType = request.headers["content-type"] ?? "";
  if (!contentType.toLowerCase().startsWith("application/json")) throw httpError(415);
  const declaredLength = Number(request.headers["content-length"] ?? 0);
  if (declaredLength > limit) throw httpError(413);
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    let rejected = false;
    request.on("data", chunk => {
      size += chunk.length;
      if (size > limit && !rejected) {
        rejected = true;
        chunks.length = 0;
        reject(httpError(413));
      } else if (!rejected) chunks.push(chunk);
    });
    request.on("end", () => {
      if (rejected) return;
      try {
        const value = JSON.parse(Buffer.concat(chunks).toString("utf8"));
        if (!value || typeof value !== "object" || Array.isArray(value)) throw new Error("object required");
        resolve(value);
      } catch { reject(httpError(400)); }
    });
    request.on("error", error => reject(error));
  });
}

function httpError(statusCode) {
  const error = new Error("request rejected");
  error.statusCode = statusCode;
  return error;
}

function sendJson(response, status, value) {
  const body = Buffer.from(JSON.stringify(value));
  response.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Content-Length": body.length });
  response.end(body);
}
