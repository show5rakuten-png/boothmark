# Boothmark

**Check before you pay.** A wallet can sign a $5 coffee quote that asks for $6 worth of tokens. Boothmark lets the buyer catch that difference, compare a second offer and reject an edited copy before money moves.

Built by Bon, solo under Bon Studio, for [Long Tail · Seeker Mobile Apps](https://superteam.fun/earn/listing/long-tail-seeker-mobile-apps-with-coingecko-data). Native Android, English, Android 8 or later. No payment, swap, custody or transaction submission.

[Download the signed APK](https://github.com/show5rakuten-png/boothmark/releases/download/v0.3.1/Boothmark.apk) · [Watch the 1:52 demo](https://www.youtube.com/watch?v=Ysw4NFOqj44) · [60-second guide](docs/quick-start.md) · [Test results](docs/tests.md)

Install version 0.3.1 on Android. Start with the offline samples, then use a test wallet to sign a live quote. Check the APK checksum in the [release notes](https://github.com/show5rakuten-png/boothmark/releases/tag/v0.3.1). Live prices use the [hosted service](https://boothmark-market.boothmark-561c4f.workers.dev/). No local proxy or API key is needed by reviewers.

[Bon Studio on X](https://x.com/BonStudioDev) · [Support](mailto:bonstudio.dev@proton.me) · [Privacy](https://boothmark-market.boothmark-561c4f.workers.dev/privacy) · [Terms](https://boothmark-market.boothmark-561c4f.workers.dev/terms) · [Copyright](https://boothmark-market.boothmark-561c4f.workers.dev/copyright)

## Try it in one minute

1. Tap **Try two sample quotes**. Both training messages have real Ed25519 signatures and expired timestamps. Their $0.008 example price is fictional. The first asks for 750 SKR, worth $6 at that rate.
2. Tap **Compare a second quote**. A different wallet signed 625 SKR, worth $5. Both signatures pass. Confirm the actual shop independently.
3. Change **750 to 759** with one tap. The original signature fails. This entire guide works offline.
4. For the live judging flow, install [the tested official Fake Wallet v1 APK](https://github.com/solana-mobile/mobile-wallet-adapter/releases/download/%40solana-mobile/wallet-adapter-mobile%403.0.1/fakewallet-v1-debug.apk) on a disposable emulator. Tap **Make a live quote**, connect, sign the message and open the card on the same phone. Keep it as the first quote and repeat with a different amount. Never import a funded seed.

## Recorded on Android 14

<img src="docs/screens/home.png" width="23%" alt="Buyer can open the offline guide or scan an offer"> <img src="docs/screens/connect.png" width="23%" alt="Fake Wallet verifies the Android domain"> <img src="docs/screens/gap.png" width="23%" alt="A valid signature, unverified shop and price gap"> <img src="docs/screens/realpair.png" width="23%" alt="Two live signed quotes compared at one reference price">

## How CoinGecko API is used

[Powered by CoinGecko API](https://www.coingecko.com/en/api/). The Worker checks a finalized Solana mint and its decimals through PublicNode. It reads CoinGecko on-chain token pricing and the first page of pools for that exact mint. Both pool orientations are supported. It deduplicates pools, ranks by reported USD reserves and shows up to three prices, recent activity and the largest two-sided reserve. Liquidity can be thin. A reference cannot guarantee execution.

The seller suggestion divides listed USD by token USD and rounds up to the mint precision. The buyer sees (requested units × token USD − listed USD) ÷ listed USD × 100, computed before display rounding. A positive gap means the requested tokens exceed the listed price. Open the calculation for the actual operands. A 5% absolute gap prompts review. Fetch time marks service retrieval and can lag the underlying market. The service caches a result for 45 seconds. The phone treats it as stale after 90 seconds and blocks new signatures until refreshed.

The live allowance stops December 31, 2026 at 00:00 UTC. Limits or outages can interrupt it sooner. [Continuity options](docs/continuity.md) cover offline use and a separately tested keyless data candidate. There is no automatic paid fallback.

## How Solana Mobile is used

The official Kotlin Compose minimal template supplied the scaffold. Seeker Connect uses Mobile Wallet Adapter to authorize and sign a readable five-minute offer on mainnet. The signed fields bind the wallet, item, dollar price, token amount, exact mint, times and unique ID. Boothmark verifies Ed25519 before showing a QR and again on import. Use camera, image, pasted text or Android sharing. A recipient needs Boothmark to interpret the quote.

SKR is the default seller mint. USDC and indexed custom mints are supported. Compare two signed offers for the same item label, listed USD and mint. One market reference prices the difference. Offline comparisons retain the signed quantities. Check portion size, fees, the full address and expiry independently. Anyone can copy a quote.

The optional Seeker Genesis Token lookup is a public address observation. After explicit selection it queries Solana mainnet directly, checks Token-2022 holdings, group membership and metadata pointer. A result cannot authenticate a person, a shop or the phone in use. No reward, login or trust badge depends on it. See [Solana Mobile’s SGT implementation](https://github.com/solana-mobile/skr-js/tree/main/packages/skr-genesis-token). Physical Seeker behavior is untested.

All quote, comparison, market service and training functionality was created during the hackathon. See [privacy](docs/privacy.md), [terms](docs/terms.md), [copyright](docs/copyright.md), [notices](NOTICE.md) and [release instructions](docs/release.md).

## Local development

Use Node 24, JDK 21, Android SDK platform 37, Build Tools 37.0.0, platform-tools and an Android 8+ emulator. Set JAVA_HOME and ANDROID_HOME. On Windows use an ASCII checkout path for Android tooling and run gradlew.bat. Local tests use built-in Node modules. The hosted version runs on Cloudflare Workers.

Use [.env.example](.env.example) as a format reference. Set COINGECKO_API_KEY only in a private server environment outside source control and synced folders. The commands below inherit that environment. No key is needed for unit tests or the offline Android guide.

```sh
node --test server/market.test.mjs server/budget.test.mjs
node server/smoke.mjs
node server/market.mjs
```

In a second terminal with an emulator running, install Fake Wallet and run the following.

```sh
adb install -r /path/to/fakewallet-v1-debug.apk
adb reverse tcp:8787 tcp:8787
cd mobile
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n app.boothmark.dev/app.boothmark.MainActivity
./gradlew connectedDebugAndroidTest
```

The debug package uses a separate ID and loopback by default. Its reserved .invalid identity cannot verify. The distribution APK uses the controlled HTTPS origin for both market lookup and wallet identity. See the [verified wallet prompt](docs/screens/connect.png) and [release instructions](docs/release.md).
