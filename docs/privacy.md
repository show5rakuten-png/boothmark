# Boothmark privacy notice

Bon Studio is the publishing name of Bon, the individual developer of Boothmark. This notice covers the Android hackathon preview and its market service. Effective December 6, 2026.

## What stays on the phone

You can use the practice guide without an account, wallet or connection. The camera reads a QR when you choose to scan. Image import reads the image you select. Pasted and shared text can also contain quotes. Boothmark verifies signatures locally. It does not send images, item names, signed quotes or signatures to its market service. Avoid personal details in a quote.

The app stores the last quote you issued, one optional pinned public wallet address and wallet authorization state in app-private storage. The first quote selected for comparison, inputs and open screens can survive Android activity restoration. Clear the comparison in the checker, forget the pin or disconnect the wallet in the seller screen. Clearing app storage removes local app data. A wallet, clipboard, photo library, other apps or recipients may retain separate copies.

## Wallets and sharing

Connecting asks your chosen wallet for authorization and a public address through Seeker Connect and Mobile Wallet Adapter. Signing sends the readable quote to the wallet and returns a signature. Boothmark never requests a seed phrase or private key. The wallet may keep its own history and contact the identity website to verify the app. Boothmark sends no payment or on-chain transaction.

A displayed QR or shared message exposes the item, USD price, token amount, mint, wallet address, times, quote ID and signature to anyone who obtains it. A public address can be linked to blockchain activity. Copies can persist after expiry. You decide whether to show a QR or share text and which recipient app to use.

## Network requests

Opening a live seller screen or checking a signed quote can trigger a market lookup. The app sends the exact public mint in the HTTPS path to a Cloudflare Worker. The Worker queries PublicNode for finalized Solana mint information and CoinGecko for token pricing and pools. It sends the mint to those providers. The CoinGecko credential stays on the service. Following an attribution link opens an external website.

The optional Seeker Genesis Token check is separate. Only when you request it, the phone sends the signing wallet address directly to the public Solana mainnet RPC at api.mainnet.solana.com and may request associated public mint records. The RPC operator sees connection metadata including the phone network IP. The result describes public holdings at a point in time. Skip the check to avoid this disclosure.

## Logs, limits and retention

Cloudflare processes connection details such as IP, timing, request path and headers. Boothmark uses a salted, daily changing network identifier for abuse limits. IPv6 addresses share a /64 bucket. The application ledger stores counters, public mint keys, short market results and failure delays. A successful result can be reused for 45 seconds and a missing market for 120 seconds. Expired entries may remain stored until the first admitted request of a later UTC day. Aggregate usage counters persist across restarts. Provider backups and network logs can follow different retention schedules.

The Worker configuration disables Workers observability. Application code does not intentionally log raw IPs, wallet addresses, request bodies or secrets. This does not disable all provider security or operational logs. Cloudflare, CoinGecko, PublicNode, the Solana public RPC operator, wallet software and services you choose have their own practices and may process data in other regions. Boothmark includes no advertising or analytics SDK.

## Your choices

Use the offline sample, decline camera access, import an image, skip public holding checks or decline a wallet prompt. Live prices require network access. Removing local data cannot erase public blockchain records or copies held by others.

## Contact and external links

For privacy questions or requests, email Bon Studio at bonstudio.dev@proton.me. If you write to us, your email provider and our mailbox provider, Proton Mail, process your address, message and attachments. We use your message to handle your request. Correspondence may remain in the mailbox. Avoid sending wallet secrets, private quotes or personal documents. Opening a link to X or another external site connects you to that service under its own privacy terms.
