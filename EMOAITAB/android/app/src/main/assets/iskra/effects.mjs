const EVENT_EFFECTS = Object.freeze({
  tap: "flower",
  joke: "laugh",
  music: "music",
  news: "news",
  sleep: "sleep",
  wake: "wake",
  celebration: "celebrate",
  "strong-shake": "stars",
  explanation: "professor",
  "mail-check": "mail",
  "weather-sunny": "weather-sun",
  "weather-cloudy": "weather-clouds",
  "weather-rain": "weather-rain",
  "weather-wind": "weather-wind",
  "weather-storm": "weather-storm",
  "weather-snow": "weather-snow",
  "weather-mixed": "weather-mixed"
});

const VISUAL_EFFECTS = new Set(Object.values(EVENT_EFFECTS));
const WEATHER_EFFECTS = Object.freeze({
  sunny: "weather-sun",
  cloudy: "weather-clouds",
  rain: "weather-rain",
  windy: "weather-wind",
  storm: "weather-storm",
  snow: "weather-snow",
  mixed: "weather-mixed"
});

export function effectForEvent(event) {
  return EVENT_EFFECTS[event] ?? null;
}

export function isVisualEffect(effect) {
  return VISUAL_EFFECTS.has(effect);
}

export function weatherEffectForCondition(condition) {
  return WEATHER_EFFECTS[condition] ?? null;
}
