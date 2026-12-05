# Release and service operations

The [identity site](https://boothmark-market.boothmark-561c4f.workers.dev/), market service, privacy notice, terms and copyright pages are live. Run `python tools/policy_pages.py` after editing the policy documents. Check the resulting pages before an approved deployment. Repository, APK, video and contest publication require separate owner approval.

## Service

The [identity statement](https://boothmark-market.boothmark-561c4f.workers.dev/.well-known/assetlinks.json) binds app.boothmark to the distribution certificate. The Android App Link filter covers only /app. The public service accepts exact mint lookups, uses finalized Solana mint accounts through PublicNode, and requests two CoinGecko resources. The local Node server is for isolated development. Never expose it directly.

Use only an account confirmed to be on Workers Free with no automatic paid upgrade. Check the [Workers limits](https://developers.cloudflare.com/workers/platform/pricing/) and [SQLite Durable Objects limits](https://developers.cloudflare.com/durable-objects/platform/pricing/). Exhaustion can interrupt service. A public client cannot keep a shared access password confidential. These controls bound spending and reduce abuse. Distributed traffic can still deny availability.

|Control|Behavior|
|---|---|
|Edge|Approximate 12 requests per minute per daily salted network identifier. IPv6 addresses share a /64. Missing bindings fail closed.|
|SQLite admission|One fixed Durable Object. Per network, 12 per UTC minute, 240 admitted requests and 60 refreshes per UTC day. Global daily admission stops at 12,000.|
|Refresh reservations|Up to 4 concurrent, 12 per minute. Each UTC hour reserves separate ceilings of 20 for SKR, 20 for USDC and 10 for all custom mints combined. Custom daily ceiling of 240.|
|Hard provider ceiling|1,200 refreshes per UTC day, 18,000 per UTC month, 24,000 over this ledger's lifetime. Each reservation permits at most two CoinGecko calls. The respective ceilings are 2,400, 36,000 and 48,000 calls. Other clients of the same key and local smoke tests are outside this ledger.|
|Failure handling|Commit before network access. No refunds on errors, no redirects, no automatic provider retries. Cache from fetch time for 45 seconds, unsupported markets for 120 seconds. Coalesce same-mint work. Pause on upstream failure for 45 seconds or 180 after provider throttling. The phone blocks stale signing and still checks signatures offline.|
|Grant end|Stop serving market data at 00:00 UTC on December 31, 2026, conservatively before grant expiry. Do not buy an extension. Offline verification remains available.|

Keep the same Worker, binding, migration and object name across updates. Recreating storage or rolling it back can reset the ledger. Stop service before any recovery, reconcile provider usage and reduce remaining limits first. Check both dashboards during judging. If necessary remove the Worker secret COINGECKO_API_KEY to stop lookups, disable the route to stop all service, and rotate any compromised key at its issuer. Never enable a paid fallback. Keep the signing key, credentials and access logs private.

For a separate deployment copy only worker.mjs, lookup.mjs, edge.mjs, budget.mjs, pages.mjs and wrangler.json to an isolated directory. Set a unique Worker name, owned workers.dev host, rate-limit namespace and signing fingerprint in the config. The icon and fingerprint are public. Deploy with Wrangler 4 on Workers Free. Enter COINGECKO_API_KEY and an independent random IP_SALT of at least 32 characters through encrypted Worker secrets. Never put values in command arguments or config. The service rejects market requests until both exist. Keep preview URLs disabled. Adapt the public constants in verify-live.mjs to your deployment before running it. The optional --limit-test briefly throttles your network.

## Android release

Use JDK 21, SDK 37 and the included Gradle wrapper. Keep the distribution keystore outside the checkout. Back up the encrypted key and its recovery password separately. For the existing identity use the original signing key. A new key requires an updated association and cannot update existing installs signed with the original.

```sh
cd mobile
./gradlew -PboothOrigin=https://boothmark-market.boothmark-561c4f.workers.dev assembleRelease
zipalign -c -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk
apksigner sign --ks /private/release.p12 --out Boothmark.apk app/build/outputs/apk/release/app-release-unsigned.apk
apksigner verify --verbose --print-certs Boothmark.apk
```

Compare the certificate with the live statement. Install on an empty emulator with official Fake Wallet. Check that `adb reverse --list` is empty and `adb shell pm get-app-links app.boothmark` reports verified. Inspect the wallet verification screen separately. Sign only a quote message. Repeat image import, independent pricing, tamper rejection, expiry and outage checks after changes.

## Publication

Build the source archive only with `python tools/review_bundle.py` and a private local scan reference. Review tools/public-files.txt whenever files change. Run `python tools/test_bundle.py` and `python tools/review_bundle.py --history PATH_TO_CLEAN_REPO`. Inspect screenshots and footage manually. Never share a whole workspace, existing Git database, local credentials or signing material. Only use a fresh repository made from the audited export. Secret scanning is a safeguard with limited coverage.

Before submitting, confirm eligibility and verify the submission by Bon (Bon Studio, @BonStudioDev). Obtain separate approval before making the GitHub repository public, distributing the APK or publishing the video. Use tag v0.3.1 with the exact asset name Boothmark.apk. Link the English demo in the README, remove the staging sentence and test every public link. Check the [official listing](https://superteam.fun/earn/listing/long-tail-seeker-mobile-apps-with-coingecko-data) and links while signed out. Obtain final submission approval. Deadline December 16, 2026 at 08:59 JST. A dApp Store listing is optional and requires a separate review.
