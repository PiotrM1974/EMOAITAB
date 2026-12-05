/*
 * Bezpieczna granica UI. Moduł nie otwiera mikrofonu, nie pobiera klucza API i
 * nie łączy się bezpośrednio z OpenAI. Rzeczywisty kanał tekstu i audio dostarczy
 * natywna aplikacja po parowaniu urządzenia i wykryciu lokalnego hasła ISKRA.
 */
export class Conversation {
  constructor({ onState = () => {}, onCaption = () => {}, onUsage = () => {}, onError = () => {}, onAction = () => {} } = {}) {
    Object.assign(this, { onState, onCaption, onUsage, onError, onAction });
    this.channel = null;
  }

  async connect() {
    if (!window.AndroidGateway?.isPaired?.()) throw new Error("Najpierw skonfiguruj bezpieczne połączenie EMOAITAB.");
    this.channel = { readyState: "open" };
    return this.channel;
  }

  sendText(text) {
    if (typeof text !== "string" || !text.trim() || text.length > 1000) throw new Error("Wpisz krótką wiadomość.");
    if (!this.channel || this.channel.readyState !== "open" || typeof window.AndroidGateway?.sendText !== "function") {
      throw new Error("Usługa EMOAITAB nie jest połączona.");
    }
    window.AndroidGateway.sendText(text.trim());
  }

  receive(result) {
    if (!result || typeof result !== "object") return;
    if (!result.ok || typeof result.text !== "string") {
      this.onState("offline");
      this.onError("Nie udało się uzyskać odpowiedzi AI. Sprawdź połączenie z usługą.");
      return;
    }
    this.onCaption(result.text, false);
    if (["neutral", "curious", "happy", "surprised", "annoyed", "sad", "sleepy", "dizzy"].includes(result.expression)) {
      this.onAction("set_face_expression", JSON.stringify({ expression: result.expression, duration_ms: 8000 }), "ai-expression");
    }
    if (["news", "flower", "laugh", "music", "sleep", "wake", "celebrate", "stars", "professor", "weather-sun", "weather-clouds", "weather-rain", "weather-wind", "weather-storm", "weather-snow", "weather-mixed"].includes(result.visualEffect)) {
      this.onAction("set_face_effect", JSON.stringify({ effect: result.visualEffect, preserveExpression: true }), "ai-visual-effect");
    }
    this.onState("idle");
  }

  speakUnprompted() {
    throw new Error("Samodzielne wypowiedzi są wyłączone. Rozmowa zaczyna się po słowie ISKRA.");
  }

  close() {
    this.channel = null;
  }
}

window.onEmoAiResponse = result => window.iskraConversation?.receive(result);
