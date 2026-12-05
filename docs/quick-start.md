# Your first minute with Boothmark

No wallet, balance, camera or connection is needed for the first three steps.

|Time|Tap|What to notice|
|---|---|---|
|0–15 s|Check a quote → Try two sample quotes|A wallet really signed the practice message. The shop remains unverified. At the fictional $0.008 rate, 750 SKR is $6 for a $5 coffee.|
|15–35 s|Compare a second quote|Another wallet signed 625 SKR. Both signatures pass. The difference is 125 SKR for the same listed item.|
|35–50 s|Change 750 to 759 and verify|The unchanged signature fails against the edited text. Both training messages are expired and stay separate from live offers.|
|50–60 s|Make a live quote|Switch to the real seller workflow. Live pricing requires a connection.|

## Verify the wallet flow

Install [the official Fake Wallet v1 debug APK](https://github.com/solana-mobile/mobile-wallet-adapter/releases/download/%40solana-mobile/wallet-adapter-mobile%403.0.1/fakewallet-v1-debug.apk) on a disposable Android emulator. This is the build used in the demo. Its SHA-256 is `269c0357b05d039dc544d777a06fb10092c340d9606a89d192911d7ba82da3aa`. Never enter a funded seed phrase. Keep Coffee, $5 and SKR. Use the suggested quantity or enter a different one. Connect, look for domain verification, approve the quote message and tap Check this card on this phone beneath the QR. No transaction is needed.

Open How was this calculated? and inspect the pool evidence. Tap Keep as first quote. Make and sign another offer for the same item, USD price and mint with a different quantity, then check it. Both wallet signatures are checked separately. The comparison uses one reference price. A signed difference in token units remains readable offline. Confirm size, fees and the seller in person.

If prices pause, wait for the indicated interval and refresh. The current grant has a hard cutoff. Never interpret a valid or pinned wallet as a verified merchant.
