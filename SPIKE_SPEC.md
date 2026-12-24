# Android Antigravity Interactions API Smoke Test

## Purpose

Verify that a native Android app can call Google's Gemini Developer API Interactions API directly, start a background Antigravity agent interaction, retrieve its status/result, and inspect usage metadata.

This is a disposable API validation spike. It is separate from Pokke and does not modify Pokke source code or architecture.

## Scope

- Enter a Gemini API key and prompt in the Android app.
- Call `POST https://generativelanguage.googleapis.com/v1beta/interactions`.
- Use the `antigravity-preview-09-2026` agent with a remote environment.
- Explicitly pin `agent_config.model` to `gemini-4-hydrogen` for reproducible Free Tier testing.
- Start background execution and retrieve the Interaction ID.
- Poll `GET /v1beta/interactions/{id}` and display the raw HTTP response.
- Inspect token usage returned by the API.
- Set `agent_config.max_total_tokens` to bound an interaction's token consumption. The default UI value is 10,000 tokens and can be changed before starting a request.
- Explicitly set `store: true` for background interaction persistence.
- Provide a cancel action using `POST /v1beta/interactions/{id}/cancel`. Enable it only for documented cancellable states: `queued`, `in_progress`, and `requires_action`.

## Security and cost controls

- API keys are held in Compose screen memory only and are not persisted.
- Background interactions explicitly use `store: true`; cancellation is available while the interaction is running or requires action.
- Stored interaction retention is 1 day on the Free tier and 55 days on the Paid tier (configurable in AI Studio). Free-tier prompts/responses may be used to improve Google products; Paid-tier content is not. The UI warns users not to submit sensitive data.
- Never commit, log, or share API keys, Interaction IDs, or response signatures.
- Clipboard diagnostics use an explicit field whitelist; raw response text is never copied or regex-scrubbed.
- This is a local smoke-test app, not a production credential architecture. Do not distribute it as a production client.
- Antigravity agent usage follows pay-as-you-go pricing based on underlying Gemini model tokens and tools used. Free-tier projects include a free rate limit and usage quota. Environment compute (CPU, memory, sandbox execution) is not billed during the preview period.
- Google's published example estimates vary by task: research $0.30–$1.00, document generation $0.30–$1.30, process/system design $0.25–$0.80, and data analysis $0.70–$3.25. Complex interactions can reach 3–5 million tokens and about $5. These are indicative examples, not a guaranteed cap.
- `max_total_tokens` covers input, output, and thinking tokens; cached tokens are excluded. The service checks the limit between model steps, so actual usage can exceed the configured cap by up to one model step.
- API usage metadata is not itself a billing receipt. Confirm actual charges in Google AI Studio billing/usage.
- Google AI Studio supports per-project monthly spend caps, but the cap has an approximately 10-minute enforcement delay; it is not a hard per-interaction stop. Do not rely on it instead of `max_total_tokens`.
- For the supplied 5,480 input / 30 output-plus-thinking token run, the documented default Gemini 4 Hydrogen Standard rates ($1.50 / 1M input, $7.50 / 1M output) imply an estimated $0.008445 before any separately billed tool usage. Free tier token rates are free within quota. This is an estimate, not an account billing record; confirm the actual project tier and invoice/usage entry in AI Studio.

## Verified on a physical Android device

On 2026-12-24, the user supplied a screenshot showing:

- Interaction creation: HTTP 200.
- Interaction retrieval: HTTP 200.
- Final status: `completed`.
- Agent: `antigravity-preview-09-2026`.
- Environment: `remote`.
- Model output: `API connection successful.`.
- Usage: 5,480 input tokens, 5 output tokens, 25 thought tokens, 5,510 total tokens, 0 cached tokens, 0 tool-use tokens.

This proves a successful API interaction and result retrieval on the tested device. Actual billed amount/account tier has not yet been confirmed. The screenshot predates the token-budget UI addition, so the new budget field still requires a fresh device test.

## CI

- Use standard GitHub-hosted `ubuntu-latest` runners only.
- Set up JDK 21.
- Run `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`.
- Upload a short-retention Debug APK artifact for device testing.
- Do not require repository secrets or paid external infrastructure.

## Working rules

1. Keep this spike separate from Pokke and PokkeRPA.
2. Do not add credentials, user data, or signing keys.
3. Keep PR #3 Draft and unmerged until explicitly approved.
4. PR #4 is a temporary CI/artifact-validation PR; do not merge it.
5. Distinguish CI build success from physical-device API success and from confirmed billing.
6. Review diffs for accidental files, credentials, personal data, and unnecessary dependencies.

## Acceptance criteria

- The app builds in Debug and automated unit tests pass.
- A physical Android device can create a background interaction and retrieve a completed result.
- The app exposes token usage metadata, a configurable token budget, and a cancellation control.
- The result panel has a one-tap copy action that generates a timestamped diagnostic report from an explicit whitelist. It may include HTTP status, known interaction status, pinned/requested model, validated response model, and numeric usage counters only. It must never include Interaction ID, prompt/input, generated result/output, signatures, API keys, or arbitrary raw response fields. Malformed JSON must produce a safe parse-error marker without copying raw response text. The on-screen raw response remains unchanged.
- Credentials are not persisted or committed.
- Actual billing status is verified separately in Google AI Studio.
