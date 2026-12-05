# EMOAITAB private service

The service accepts the tablet's one-time pairing code and OpenAI API key. It stores only the device token hash and an AES-256-GCM encrypted API key. The encryption master key, TLS private key, pairing code and state file are host secrets and must stay outside the APK and Git.

## Host setup

Use Node.js 20 or newer. Copy `.env.example` values into the host's secret environment, set trusted TLS certificate and private key paths, and provide a random 32-byte master key as 64 hex characters. Keep the master key separately backed up: losing it makes the encrypted API key unreadable. Generate a fresh one-time pairing code immediately before initial pairing, then remove it from the host environment and restart the service. Expose the service only through a trusted HTTPS certificate.

Run `npm start` from this directory. The process does not load an `.env` file and does not print secrets. Do not put secret environment files in this repository. Restrict write access to the data directory and host secret manager. Back up `state.json` only as encrypted data.

## Current API

- `POST /v1/pair` consumes the single-use pairing code and returns a random device bearer token once.
- `GET /v1/status` returns pairing and API-key configuration state.
- `PUT /v1/openai-key` replaces the encrypted API key; `DELETE` removes it.
- `DELETE /v1/devices/current` revokes the tablet token and removes the API key.

Responses use no-store headers. The service has no CORS endpoint and rejects plain HTTP by requiring TLS at the server. OpenAI Realtime transport is a later milestone; the presence camera and audio must not send data to this service until an explicit, policy-limited feature is implemented.
