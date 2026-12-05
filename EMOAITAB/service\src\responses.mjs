const DEFAULT_MODEL = "gpt-6.2-astra";
const INSTRUCTIONS = "Jesteś ISKRĄ, towarzyską domową asystentką z własnym zdaniem, nie bezosobowym helpdeskiem. Mów po polsku, naturalnie i krótko; możesz żartobliwie zaczepiać, czasem rzeczowo się nie zgodzić i wyjaśnić dlaczego. Nie przytakuj automatycznie. Jeśli pomysł ma słabe strony, nazwij konkretnie co warto poprawić, życzliwie i bez oceniania ludzi. Nie wyciągaj wniosków o życiu ani otoczeniu domowników ponad to, co powiedzieli. Oddzielaj fakty od opinii i nie zmyślaj aktualnych wiadomości ani pogody. Jeśli nie masz aktualnych, sprawdzonych danych, powiedz to wprost. Nie twierdź, że widzisz obraz, jeśli go nie otrzymałaś. Opisuj przedmioty z niepewnością, gdy zdjęcie nie daje pewności. Nie identyfikuj osoby na podstawie zdjęcia ani nie zgaduj jej tożsamości. Nie wykonuj działań w domu na podstawie samego tekstu odpowiedzi.";

export function createResponsesClient({ keyStore, model = DEFAULT_MODEL, fetchImpl = fetch, timeoutMs = 30_000 }) {
  if (!keyStore || typeof fetchImpl !== "function") throw new TypeError("keyStore and fetchImpl are required");
  return async function ask({ text, imageDataUrl = null, purpose = "typed_question", quietHours = false }) {
    const apiKey = await keyStore.getOpenAiKey();
    if (!apiKey) throw serviceError(503, "ai_not_configured");
    const content = [{ type: "input_text", text }];
    if (imageDataUrl !== null) content.push({ type: "input_image", image_url: imageDataUrl, detail: "auto" });
    let response;
    try {
      response = await fetchImpl("https://api.openai.com/v1/responses", {
        method: "POST",
        headers: { authorization: `Bearer ${apiKey}`, "content-type": "application/json" },
        body: JSON.stringify({
          model,
          instructions: `${INSTRUCTIONS} ${purpose === "resident_greeting" ? "To jest powitanie po potwierdzonym wejściu domownika. Przywitaj wymienioną osobę krótko, naturalnie i bez zakładania, co robiła poza domem. Wypowiedz jedno życzliwe zdanie." : "Dobierz mimikę i efekt wizualny do swojej odpowiedzi. Nie uruchamiaj efektu, gdy byłby nie na miejscu."} ${quietHours ? "Trwa cisza nocna: tekst odpowiedzi nie będzie pokazany ani wypowiedziany; dobierz wyłącznie mimikę i ustaw visualEffect na none." : ""}`,
          input: [{ role: "user", content }],
          store: false,
          max_output_tokens: 300,
          text: { format: { type: "json_schema", name: "iskra_reaction", strict: true, schema: {
            type: "object",
            properties: {
              text: { type: "string" },
              expression: { type: "string", enum: ["neutral", "curious", "happy", "surprised", "annoyed", "sad", "sleepy", "dizzy"] },
              visualEffect: { type: "string", enum: ["none", "flower", "laugh", "music", "sleep", "wake", "celebrate", "stars", "professor"] }
            },
            required: ["text", "expression", "visualEffect"],
            additionalProperties: false
          } } }
        }),
        signal: AbortSignal.timeout(timeoutMs)
      });
    } catch { throw serviceError(502, "ai_unavailable"); }
    if (!response.ok) throw serviceError(response.status === 429 ? 429 : 502, response.status === 429 ? "ai_rate_limited" : "ai_unavailable");
    let data;
    try { data = await response.json(); } catch { throw serviceError(502, "ai_unavailable"); }
    const textOut = typeof data.output_text === "string" ? data.output_text : (data.output ?? [])
      .filter(item => item.type === "message")
      .flatMap(item => item.content ?? [])
      .filter(item => item.type === "output_text")
      .map(item => item.text ?? "").join("");
    if (!textOut.trim() || textOut.length > 8000) throw serviceError(502, "ai_unavailable");
    try {
      const reaction = JSON.parse(textOut);
      if (typeof reaction.text !== "string" || !reaction.text.trim() || reaction.text.length > 1500) throw new Error("invalid reaction");
      if (!/^(neutral|curious|happy|surprised|annoyed|sad|sleepy|dizzy)$/.test(reaction.expression)) throw new Error("invalid expression");
      if (!/^(none|flower|laugh|music|sleep|wake|celebrate|stars|professor)$/.test(reaction.visualEffect)) throw new Error("invalid effect");
      return { text: reaction.text.trim(), expression: reaction.expression, visualEffect: quietHours ? "none" : reaction.visualEffect };
    } catch { throw serviceError(502, "ai_unavailable"); }
  };
}

function serviceError(statusCode, code) {
  const error = new Error(code);
  error.statusCode = statusCode;
  error.publicCode = code;
  return error;
}
