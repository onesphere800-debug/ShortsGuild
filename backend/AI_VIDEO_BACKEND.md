# ShortsGuild AI video backend

## Goal

Keep provider credentials off Android devices. The Android app talks only to this backend; the backend validates requests, enforces usage limits, calls a configured video provider, and returns a job ID.

## Cost-first provider strategy

Provider pricing changes frequently. As checked on 30 December 2026, public pricing pages list low-cost model options such as Hailuo 3 Lite on Runway Dev (listed from USD 0.03/second at 480p) and H3 Max Turbo on fal (listed at USD 0.025/second). These are usage charges, not a promise of free generation. Verify the live price, model availability, output limits, and account requirements before enabling a model.

Sources:
- https://dev.runwayml.com/pricing
- https://fal.ai/pricing

Start with a provider adapter so ShortsGuild can switch models without changing Android screens. Do not promise unlimited free AI video generation: hosted video inference generally has a per-generation cost. Use a disabled-by-default provider configuration until an owner has deliberately added a valid server-side credential and budget.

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
