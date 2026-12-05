# Verification log · Boothmark 0.3.1

December 6, 2026 JST. Android package app.boothmark, version code 4. Distribution APK SHA-256 `7c52b2e56a3afcac26dfb3a4060a1f2746fe08b2508b6c1b31881052e03e5f67`.

## Automated results

|Suite|Passed|What was checked|
|---|---:|---|
|Node 24|20|Mint and pool validation, credential boundaries, coalescing, persistent SQLite budgets, cooldowns, grant cutoff, DAL and public policy routes|
|JVM|18|Ed25519, canonical encoding, field changes, clocks, price math, comparison guards, retry messages and synthetic Token-2022 extension decoding|
|Android instrumentation|6|Practice flow, PNG import, valid and altered shared text, loopback HTTP 503 with Retry-After and malformed HTTP 200|
|Python|4|Explicit export list, private paths, nested archives, secret detection and strict blank example|

48 tests passed. Run the Node and Android commands in README and `python tools/test_bundle.py`. The Android tests run in a separate debug package. The service failure tests use controlled responses. No production outage was induced. Gradle 9.7.1, JDK 21 and SDK 37 assembled release and debug artifacts. Android lint reported zero errors and seven warnings covering orientation, Kotlin convenience functions and version catalog usage.

## Judge installation

We used a new Android user on an Android 14 x86_64 emulator. It had no third-party apps initially. We installed official Fake Wallet and then the signed APK into that profile with no prior Boothmark data. The emulator OS was reused. ADB reverse was empty. The installed APK hash matched the distribution file. Alignment, v2 and v3 signing passed. Package inspection included arm64-v8a. No physical ARM device was tested.

- Android reported the [HTTPS domain](https://boothmark-market.boothmark-561c4f.workers.dev/.well-known/assetlinks.json) as verified. [Fake Wallet](screens/connect.png) independently displayed successful verification. No manual domain override was used.
- The scripted guide reached [one-digit rejection](screens/reject.png) about 23 seconds after recording began. This is a demonstration time, not a user study. The two signed practice messages are verified with the production Ed25519 path. Their market rate is fictional.
- The wallet authorized and signed two live offers. The [first](screens/gap.png) asked for 750 SKR for a $5 coffee. At that fetch it was worth $5.68, +13.59% before display rounding. The app exposed the [calculation](screens/math.png) and [pool evidence](screens/pools.png).
- We reopened the last issued quote after leaving the first session, kept it again and signed a second quote for 625 SKR. The [follow-up comparison](screens/realpair.png) used one refreshed reference for both quantities and showed 125 SKR less, worth $0.95 at that time. Session comparisons need to be selected again after the session ends.
- In airplane mode with Wi-Fi disabled, refreshing withheld the live price. The [signature and quantity difference](screens/offlinepair.png) remained readable. Connectivity was restored. A second emulator profile imported the actual QR screenshot from Photos and [showed expiry separately](screens/expired.png).
- The optional [Genesis Token lookup](screens/genesis.png) queried the public Solana RPC directly and returned no matching holding for the test signer at finalized slot 477877955. An earlier prototype encountered a restricted PublicNode method. The final lookup uses api.mainnet.solana.com. Synthetic extension tests cover a positive match, mismatches and truncation. A real positive holding, hardware ownership and SIWS authentication were not verified. This lookup grants no privileges.
- The [150% font scale](screens/large.png) walkthrough reached the rejection screen. We restored the default scale. Headings, readable state labels and scrolling support larger text. TalkBack, switch access and a full accessibility audit remain untested.

## Service and limits

The deployed endpoint returned SKR, USDC and wrapped SOL through `node server/verify-live.mjs`. Repeated reads matched. Prior controlled cache traffic returned 429 and Retry-After. Restart, cutoff and concurrency tests use local SQLite. After the policy deployment on December 6 we repeated the 20 Node tests and four packaging tests, verified the HTTPS bodies and support links on the home, identity, privacy, terms and copyright pages, repeated the three market checks and reverified the Android domain. The APK is unchanged. The JVM, instrumentation and wallet results above are from the earlier run on this version.

The 112-second English video uses real emulator footage, synthetic speech and a labeled follow-up screen from the second signing. No funded wallet, real transfer, store submission or physical Seeker was used. Optical scanning, real two-phone handoff, other wallet vendors, Seed Vault, merchant demand and sustained public load remain unverified.
