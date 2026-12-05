const timePattern = /^(?:[01]\d|2[0-3]):[0-5]\d$/;
const numericRanges = {
  maxUnpromptedPerDay: [0, 3],
  minimumUnpromptedIntervalMinutes: [1, 1440],
  newsRefreshesPerDay: [0, 2],
  newsExpiryHours: [1, 168]
};
const booleanPreferences = ["captionEnabled", "proactiveEnabled", "newsEnabled"];

function isTimezone(value) {
  if (typeof value !== "string" || !value) return false;
  try {
    new Intl.DateTimeFormat("en-US", { timeZone: value });
    return true;
  } catch {
    return false;
  }
}

export function restoreSettings(raw, defaults) {
  const fallback = { ...defaults, quietHours: { ...defaults.quietHours } };
  let saved;
  try {
    saved = typeof raw === "string" ? JSON.parse(raw) : {};
  } catch {
    return fallback;
  }
  if (!saved || typeof saved !== "object" || Array.isArray(saved)) return fallback;

  const restored = { ...fallback };
  if (isTimezone(saved.timezone)) restored.timezone = saved.timezone;

  if (saved.quietHours && typeof saved.quietHours === "object" && !Array.isArray(saved.quietHours)) {
    for (const boundary of ["start", "end"]) {
      if (typeof saved.quietHours[boundary] === "string" && timePattern.test(saved.quietHours[boundary])) {
        restored.quietHours[boundary] = saved.quietHours[boundary];
      }
    }
  }

  for (const [key, [min, max]] of Object.entries(numericRanges)) {
    if (Number.isSafeInteger(saved[key]) && saved[key] >= min && saved[key] <= max) restored[key] = saved[key];
  }
  if ([0, 1, 2].includes(saved.chattiness)) restored.chattiness = saved.chattiness;
  for (const key of booleanPreferences) {
    if (typeof saved[key] === "boolean") restored[key] = saved[key];
  }
  return restored;
}
