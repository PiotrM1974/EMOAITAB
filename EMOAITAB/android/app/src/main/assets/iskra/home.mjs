export function createHome() {
  const state = {
    hue: { on: true, brightness: 70, online: true },
    samsung: { power: false, volume: 18, input: "HDMI1", online: true },
    play: { power: false, channel: 1, online: true }
  };
  const clone = value => structuredClone(value);
  const result = (ok, action, changes = [], error) => ({ ok, action, changes, ...(error ? { error } : {}) });
  function perform(action, args = {}, origin = "user", callId) {
    if (origin !== "user") return result(false, action, [], "not_allowed");
    if (!Object.hasOwn(state, action === "hue_set" ? "hue" : action === "tv_set" ? "samsung" : action === "play_set" ? "play" : "none")) {
      if (action !== "cinema_scene") return result(false, action, [], "invalid_command");
    }
    if (callId && state.callIds?.includes(callId)) return result(false, action, [], "duplicate_call");
    const changes = [];
    const set = (device, key, value) => {
      if (!state[device].online) { changes.push({ device, ok: false, error: "device_offline" }); return false; }
      state[device][key] = value;
      changes.push({ device, key, value, ok: true });
      return true;
    };
    if (action === "hue_set") {
      if (args.room !== "salon" || (!Object.hasOwn(args, "on") && !Object.hasOwn(args, "brightness")) || (args.on !== undefined && typeof args.on !== "boolean") || (args.brightness !== undefined && (!Number.isInteger(args.brightness) || args.brightness < 1 || args.brightness > 100))) return result(false, action, [], "invalid_command");
      for (const key of ["on", "brightness"]) if (Object.hasOwn(args, key)) set("hue", key, args[key]);
    } else if (action === "tv_set") {
      if (args.device !== "samsung") return result(false, action, [], "invalid_command");
      const keys = ["power", "volume", "input"].filter(key => Object.hasOwn(args, key));
      if (keys.length !== 1 || (args.power !== undefined && typeof args.power !== "boolean") || (args.volume !== undefined && (!Number.isInteger(args.volume) || args.volume < 0 || args.volume > 100)) || (args.input !== undefined && !["TV", "HDMI1", "HDMI2"].includes(args.input))) return result(false, action, [], "invalid_command");
      set("samsung", keys[0], args[keys[0]]);
    } else if (action === "play_set") {
      if (args.device !== "play") return result(false, action, [], "invalid_command");
      const keys = ["power", "channel"].filter(key => Object.hasOwn(args, key));
      if (keys.length !== 1 || (args.power !== undefined && typeof args.power !== "boolean") || (args.channel !== undefined && (!Number.isInteger(args.channel) || args.channel < 1 || args.channel > 999))) return result(false, action, [], "invalid_command");
      set("play", keys[0], args[keys[0]]);
    } else if (action === "cinema_scene") {
      if (Object.keys(args).length) return result(false, action, [], "invalid_command");
      set("hue", "brightness", 20);
      if (set("samsung", "power", true)) set("samsung", "input", "HDMI1");
    } else return result(false, action, [], "invalid_command");
    if (callId) (state.callIds ??= []).push(callId);
    return result(changes.every(change => change.ok), action, changes, changes.some(change => !change.ok) ? "device_offline" : undefined);
  }
  return { getState: () => clone({ hue: state.hue, samsung: state.samsung, play: state.play }), setOnline(device, online) { if (!Object.hasOwn(state, device) || typeof online !== "boolean") throw new TypeError("invalid device"); state[device].online = online; }, perform };
}

export const HOME_TOOLS = [
  { type: "function", name: "hue_set", description: "Zmienia światło Hue w salonie wyłącznie po wyraźnej prośbie użytkownika.", parameters: { type: "object", properties: { room: { type: "string", enum: ["salon"] }, on: { type: "boolean" }, brightness: { type: "integer", minimum: 1, maximum: 100 } }, required: ["room"] } },
  { type: "function", name: "tv_set", description: "Zmienia telewizor Samsung wyłącznie po wyraźnej prośbie użytkownika.", parameters: { type: "object", properties: { device: { type: "string", enum: ["samsung"] }, power: { type: "boolean" }, volume: { type: "integer", minimum: 0, maximum: 100 }, input: { type: "string", enum: ["TV", "HDMI1", "HDMI2"] } }, required: ["device"] } },
  { type: "function", name: "play_set", description: "Zmienia dekoder Play wyłącznie po wyraźnej prośbie użytkownika.", parameters: { type: "object", properties: { device: { type: "string", enum: ["play"] }, power: { type: "boolean" }, channel: { type: "integer", minimum: 1, maximum: 999 } }, required: ["device"] } },
  { type: "function", name: "cinema_scene", description: "Włącza symulowaną scenę wieczoru filmowego wyłącznie po wyraźnej prośbie użytkownika.", parameters: { type: "object", properties: {}, required: [] } }
];

export function executeHomeTool(home, name, argumentsJson, callId) {
  const allowed = new Set(HOME_TOOLS.map(tool => tool.name));
  if (!allowed.has(name) || typeof callId !== "string" || !callId || callId.length > 200) return { ok: false, action: name, changes: [], error: "invalid_command" };
  let args;
  try { args = JSON.parse(argumentsJson); } catch { return { ok: false, action: name, changes: [], error: "invalid_command" }; }
  if (!args || typeof args !== "object" || Array.isArray(args)) return { ok: false, action: name, changes: [], error: "invalid_command" };
  return home.perform(name, args, "user", callId);
}
