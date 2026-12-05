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

  speakUnprompted() {
    throw new Error("Samodzielne wypowiedzi są wyłączone. Rozmowa zaczyna się po słowie ISKRA.");
  }

  close() {
    this.channel = null;
  }
}
