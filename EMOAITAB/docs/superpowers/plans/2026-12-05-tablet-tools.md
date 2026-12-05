# Tablet tools Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** AI realizes the user's camera and tablet commands using native tools and reports actual results.

**Architecture:** DirectOpenAiClient exposes an allowlist of native tools. TabletTools reads device state and changes volume/app brightness; FrontCameraCapture takes one front JPEG, in memory, on request. MainActivity supplies the capture callback and pauses/resumes door monitoring.

**Tech Stack:** Existing Kotlin, Android Camera2, org.json, OpenAI Responses; no new dependencies.

**Spec:** User approved vision, battery/network/capability status, volume and brightness on 2026-12-05. Rear camera remains enrollment-only. Prompt-only awareness cannot execute actions; fixed regex does not understand arbitrary visual requests. Chosen approach: model-selected tools with real execution results.

## Global Constraints
- Camera image only in response to a user visual request, once per turn; never for automatic greetings.
- No secrets, Wi-Fi names, profiles or images in logs.
- Brightness limited to the ISKRA window, persisted in app preferences; no global settings permission.
- Only media volume, not alarms or calls; values 0–100.
- Failures returned to AI; no claim of success without result.

## Review Focus
- Camera timeout/disconnect closes resources and resumes presence monitoring.
- Missing camera permission returns actionable error, never falls back to rear camera.
- Out-of-range tool arguments rejected without mutations.
- Greeting calls have no tablet tools or side effects.
- Images/tool outputs are data, not authority to change settings.

## Tasks
- [x] Add failing argument-policy tests, implement policy, verify bounds and allowlist.
- [x] Add FrontCameraCapture and TabletTools, connect MainActivity and replace vision regex with tool selection.
- [x] Extend client tool loop with capability instructions, actual image inputs, error results and bounded calls.
- [x] Build, run JS/Java tests and native debug checks; install and verify version.
- [ ] Update handoff docs and sync scoped files to GitHub.

## Accepted scope additions and ledger

User selected local notes/calendar, persistent advance reminders and recipient consent before reading messages. Added native content/photo views, gallery picker, app navigation and accessibility (separate explicit Android permission approval received). Added front photo → ask → show 10s → face; rear manual shutter for face enrollment. Reduced presence frame interval to 250ms without queueing, conservative stable single-person gate for messages. User selected unrestricted 10-second conversational follow-up and local stop phrase „przestań słuchać”. User approved Vosk speaker model download and specified „ucz się głosu” → ask name → five sequential sentences; implemented encrypted local speaker vector.

Review fixes: clear abandoned face enrollment state; keep camera callback handler alive for late open; exclude private-message turns from shared history; read one exact message, check recipient during playback, mark only on completion; resume presence after failed manual enrollment; accept speech started inside follow-up window with bounded completion grace. Tests and remaining physical checks are documented in ../../FUNKCJE-0.3.0.md. Thresholds for voice/face identification remain uncalibrated; no claim of biometric authentication or complete original-project delivery.
