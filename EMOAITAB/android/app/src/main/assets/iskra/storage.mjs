function parseArray(raw) {
  if (typeof raw !== "string") return [];
  try {
    const value = JSON.parse(raw);
    return Array.isArray(value) ? value : [];
  } catch {
    return [];
  }
}

function safeLimit(limit, fallback) {
  return Number.isSafeInteger(limit) && limit >= 0 ? Math.min(limit, 1000) : fallback;
}

export function restoreDateHistory(raw, limit = 12) {
  const maxItems = safeLimit(limit, 12);
  if (maxItems === 0) return [];
  const validDates = parseArray(raw)
    .filter(value => typeof value === "string" && Number.isFinite(Date.parse(value)))
    .map(value => new Date(value))
    .sort((a, b) => a.getTime() - b.getTime());
  return validDates.slice(-maxItems);
}

function validNewsSlot(value) {
  const match = typeof value === "string" && /^(\d{4}-\d{2}-\d{2}):(morning|evening)$/.exec(value);
  if (!match) return false;
  const date = new Date(`${match[1]}T00:00:00.000Z`);
  return Number.isFinite(date.getTime()) && date.toISOString().slice(0, 10) === match[1];
}

export function restoreNewsSlots(raw, limit = 4) {
  const maxItems = safeLimit(limit, 4);
  if (maxItems === 0) return [];
  const validSlots = [...new Set(parseArray(raw).filter(validNewsSlot))];
  return validSlots.slice(-maxItems);
}

export function restoreAnnouncedNews(raw, limit = 24) {
  const maxItems = safeLimit(limit, 24);
  if (maxItems === 0) return [];
  const records = parseArray(raw)
    .filter(value => value && typeof value === "object" && !Array.isArray(value) && typeof value.topicKey === "string" && value.topicKey.trim().length > 0 && value.topicKey.trim().length <= 200 && typeof value.announcedAt === "string" && Number.isFinite(Date.parse(value.announcedAt)))
    .map(value => ({ topicKey: value.topicKey.trim(), announcedAt: new Date(value.announcedAt).toISOString() }))
    .sort((a, b) => Date.parse(a.announcedAt) - Date.parse(b.announcedAt));
  return records.slice(-maxItems);
}
