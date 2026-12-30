# ShortsGuild AI video backend

## Goal

Keep provider credentials off Android devices. The Android app talks only to this backend; the backend validates requests, enforces usage limits, calls a configured video provider, and returns a job ID.

## Zero-budget operating mode (product priority)

The hard requirement is: no paid API, no paid hosting, no subscription, and no recurring bill for the project owner or end users. Do not claim hosted generative AI video is free unless a genuinely no-cost compute source is available and its terms permit this use.

### Default launch design: on-device Short maker

- Make the Android app itself free and keep the core workflow offline-first.
- Generate one finished Short per day locally on the user's own Android device using a lightweight template renderer: text/scene cards, user-selected photos, simple pan/zoom and transitions, subtitles, and locally available text-to-speech where supported.
- Do not upload user media by default. Do not require a backend account for local rendering.
- Keep output limits and a daily local free-use allowance configurable. Be transparent that a purely local daily limit can be reset by reinstalling/clearing app data; enforceable cross-device limits require a server and therefore additional infrastructure.
- Do not describe template-based motion or photo animation as AI-generated video. Label it clearly as “Local Short Maker” until a genuine video-generation model is running.
- Optional generative AI can be added only when a verified no-cost compute grant/community host is available, with permission to use it, stable capacity, and no hidden charges. If it is unavailable, the app must continue to make Shorts locally.
- Never use a free trial, credit card billing, paid fallback, or user's compute without clear consent.

### What zero-cost can and cannot mean

Zero subscription/API/hosting spend is achievable for a local-first editor, but the user still supplies their phone, storage, battery, and internet connection for optional downloads. Fully generative video on a remote GPU cannot be promised at zero cost or guaranteed availability.

## Open-source-first video engine

Preferred first engine: **Wan2.2-TI2V-5B**, self-hosted behind the ShortsGuild backend.

Why this choice:
- The official Wan2.2 repository lists TI2V-5B as a unified text-to-video and image-to-video model, with 720p/24fps support.
- The Hugging Face model card identifies the T2V model family with an Apache-2.0 licence. Check the exact TI2V-5B model card and all dependency licences again before public/commercial launch.
- Running the model on infrastructure we control avoids a per-request commercial inference API fee. It is not literally zero-cost: GPU hosting, electricity, storage, bandwidth, and maintenance still cost money.
- Do not run inference on the Android phone. Queue jobs on a GPU worker and keep model weights and credentials server-side.

Official references:
- Wan2.2 code and model variants: https://github.com/Wan-Video/Wan2.2
- Wan2.2 T2V model card and licence: https://huggingface.co/Wan-AI/Wan2.2-T2V-A14B

Implementation approach:
1. Keep the existing provider adapter interface.
2. Add a Wan2.2 worker adapter for text-to-video and image-to-video.
3. Deploy the worker only when a suitable GPU host is configured; until then, return a clear `generation_unavailable` status rather than silently calling a paid API.
4. Start with one 5-second vertical clip per user per day, with a global GPU-hour / spend cap and a queue to prevent overload.
5. Measure real generation time and cost per successful clip before promising the free daily allowance publicly.

Alternatives such as LTX-Video have multiple model variants and licence terms; do not assume every “open” model is OSI-style open source or commercially unrestricted. Review the exact version's licence before choosing it.


## ChatGPT-assisted scripting without paid API

The product owner requires zero operating spend. Therefore do not embed an OpenAI API key or call the OpenAI API by default. ChatGPT subscriptions and API billing are separate; a ChatGPT plan does not automatically fund API calls. See https://help.openai.com/en/articles/9039756-managing-billing-for-chatgpt-and-the-api-platform.

Zero-cost first version:
- Add an “Open with ChatGPT” / “Share prompt to ChatGPT” hand-off from the script editor using Android's share sheet or a ChatGPT app/web link.
- Pre-fill a ShortsGuild prompt template (topic, language, duration, audience, tone, scene count) where supported; otherwise copy the prompt and let the user paste it.
- User reviews the generated script and explicitly imports/approves it in ShortsGuild.
- Do not scrape ChatGPT, automate its UI, reuse a user's ChatGPT session, or ask for ChatGPT passwords/cookies.
- This is a user-mediated hand-off, not a direct API integration. A true in-app API connection is optional only if separately funded by legitimate API credits or a budget.

## Publishing approval workflow (user selected option B)

Publishing must be approval-first. Never upload or schedule automatically immediately after video generation.

Before any upload, show a review screen containing:
- Video preview and playback.
- Title and description.
- Selected YouTube channel.
- Audience declaration (including the “not made for kids” choice for the user to verify).
- Visibility and exact scheduled date/time in the user's local timezone.
- A clear “Approve & schedule” action and a separate “Edit” action.

Only after the user taps “Approve & schedule” may the app start OAuth-authorized upload and scheduling. Show progress and the final YouTube video link/status. If the user leaves the review screen or does not approve, do not upload anything. Keep a manual “Upload now” action separate from “Schedule”.

## Automatic metadata generation with mandatory approval

For every finished Short, prepare these fields automatically:
- Thumbnail image generated locally from a selected video frame, with editable text overlay and safe-area checks.
- Search-friendly title.
- Short description.
- Relevant hashtags.
- Suggested tags/keywords where supported.
- Suggested publishing date/time based on user-selected schedule.

Use the locally available script and video metadata to draft these fields without a paid API. If the ChatGPT hand-off is used, the user imports the generated suggestions. Never claim metadata is AI-generated if it was produced by a basic local template.

The app must display a complete publishing preview containing the rendered video, thumbnail, title, description, hashtags, audience declaration, channel, and scheduled local date/time. Allow editing every text field and replacing the thumbnail.

**Approval rule:** Auto-generate all metadata, but do not upload or schedule automatically. Preserve the user's previously selected Preview & Approval workflow: upload/scheduling starts only after the user presses an explicit “Approve & Schedule” action. No unattended auto-posting or publishing without approval.

## YouTube upload and scheduled publishing

Use the official YouTube Data API v3 with OAuth 2.0 authorization from each channel owner. Do not collect Google passwords. Store refresh tokens securely using Android Keystore-backed encrypted storage; request only the required YouTube upload scope, explain the permission, and allow disconnect/revoke.

- Upload finished MP4 with `videos.insert` using resumable upload.
- For a scheduled upload, set `status.privacyStatus = "private"` and `status.publishAt` to a future ISO-8601 timestamp. YouTube documents that `publishAt` can only be set for a private video that has never been published.
- Show title, description, audience setting, selected channel, and scheduled local time for user review before upload.
- Make the user explicitly confirm each upload/schedule. Provide pause, cancel-before-upload, and disconnect controls.
- Set the ShortsGuild default audience metadata to “Not made for kids” only as a user-confirmable default; the channel owner must make the legally accurate audience declaration for each upload.
- The YouTube Data API has a quota system. Check the current project quota in Google Cloud Console and handle quota errors; do not promise unlimited uploads.
- API access itself does not require a paid video-generation provider, but OAuth verification, project configuration, quota restrictions, and account eligibility may apply. This integration does not create a server bill if implemented on-device, though Google may change policies or quotas.

Official references:
- Upload API: https://developers.google.com/youtube/v3/docs/videos/insert
- Scheduling field: https://developers.google.com/youtube/v3/docs/videos
- Upload guide: https://developers.google.com/youtube/v3/guides/uploading_a_video

## Android-to-backend API contract

All endpoints require HTTPS and authenticated user sessions.

### POST /v1/video-jobs

Script-to-video request:

```json
{
  "mode": "text_to_video",
  "prompt": "A cinematic sunrise over a quiet city",
  "durationSeconds": 5,
  "aspectRatio": "9:16",
  "resolution": "480p"
}
```

Image-to-video request:

```json
{
  "mode": "image_to_video",
  "prompt": "Slow cinematic camera push-in",
  "imageUploadId": "server-issued-upload-id",
  "durationSeconds": 5,
  "aspectRatio": "9:16",
  "resolution": "480p"
}
```

Response:

```json
{
  "jobId": "job_...",
  "status": "queued",
  "estimatedCostUsd": 0.15
}
```

### GET /v1/video-jobs/{jobId}

Returns `queued`, `processing`, `succeeded`, or `failed`, plus a short status message and a time-limited result URL on success.

### POST /v1/uploads

Returns a short-lived signed upload URL and an opaque upload ID. The app uploads the selected image directly to private object storage; provider credentials never reach the app.

## Mandatory server-side controls

- Authenticate every request and check ownership of every job/upload.
- Keep provider API keys in server environment secrets, never in the APK, source control, logs, or client preferences.
- Allow only approved models and bounded durations/resolutions/aspect ratios.
- Enforce per-user daily limits, a global spend ceiling, and a maximum estimated cost before starting generation.
- Require explicit confirmation of estimated cost before paid generation.
- Rate-limit job creation and polling; validate MIME type and image size.
- Store uploads privately; use short-lived signed URLs; delete abandoned uploads and expired outputs.
- Avoid logging prompts, uploaded media, access tokens, or signed URLs.
- Handle provider timeouts, retries, refunds, and failed jobs without duplicate charges.
- Add moderation and abuse checks before submitting prompts or media to a provider.

## Environment configuration (server only)

```text
VIDEO_PROVIDER=disabled
VIDEO_PROVIDER_API_KEY=
VIDEO_MODEL=
MAX_CLIP_SECONDS=5
MAX_JOB_COST_USD=0.25
DAILY_USER_BUDGET_USD=1.00
GLOBAL_DAILY_BUDGET_USD=10.00
```

The values above are conservative development guardrails, not a promise of provider pricing. Keep generation disabled until the provider, model, billing account, and limits have been reviewed and intentionally enabled.

## Current implementation status

This document defines the integration boundary only. It does not connect a live provider or generate a video. The Android app's current scene planner and image picker remain local features until the backend is deployed, authenticated, and configured.


## Free plan: one finished Short per user per day

Product requirement: every eligible user gets one successful AI-generated Short per calendar day at no charge to that user. The quota is enforced by the backend, not by the Android app.

### Quota rules

- Default allowance: 1 completed video per user per day (not one per prompt attempt).
- Use a server-side account identity and a database uniqueness constraint for (user_id, quota_date) to prevent reinstalling the app or changing devices from resetting the allowance.
- Reserve the daily slot atomically when a job is accepted. Release it if the provider definitively fails or the job is cancelled before processing; do not charge the user for failed jobs.
- A successful job consumes that day's free allowance. Repeated taps and network retries must return the existing job rather than create duplicate paid jobs (idempotency key).
- Set a strict maximum duration, resolution, and output size for the free tier. Start with a short 5-second 480p vertical clip; review actual provider costs before enabling it.
- No automatic paid fallback. If the free allowance is used, show the next reset time and stop. Never silently bill the user.
- Add per-account and global spend caps, abuse/rate limits, and an operator kill switch. The backend must reject new jobs when its daily spend cap is reached.

### Important cost distinction

“One free video per day” means free to the user, not free to operate. AI video generation providers may charge ShortsGuild for each job. The feature must remain disabled until a provider, sustainable budget, and funding method are configured. Do not advertise this as unlimited or guaranteed until the backend budget can reliably cover the quota.
