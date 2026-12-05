# After the hackathon grant

The currently deployed Worker stops serving market results on December 31, 2026 at 00:00 UTC. This conservative cutoff is earlier than the end of the advertised final day. No paid renewal or automatic provider switch is configured. The app will show a market failure and disable creation of priced offers. A paused market can persist beyond a displayed retry interval.

The offline guide, signature verification, expiry, wallet pin and comparison of signed quantities for the same item, listed USD amount and mint remain useful. An expired comparison is historical. No current dollar value is inferred from a stale market. The optional public holding check depends separately on the public Solana mainnet RPC.

## Zero-cost options

1. Keep the current cutoff and retire the Analyst secret. This is the safe default if no replacement is approved. Revoke the credential with its issuer as appropriate.
2. Evaluate the [GeckoTerminal public API](https://api.geckoterminal.com/docs/index.html). The opt-in local probe `node server/free-probe.mjs` uses no credentials. On December 6 JST, both SKR and USDC returned enough token and pool data for the existing calculation, with mint decimals checked through PublicNode. This was a workstation test. Worker access, future availability and terms for this use require separate confirmation. This endpoint is in beta.
3. Consider the [CoinGecko Demo plan](https://www.coingecko.com/en/api/pricing) only after the grant ends and the sponsor confirms eligibility. Confirm both endpoints, allowed use, current quotas and no paid conversion first. No second key was requested.

Before changing providers, review attribution, licensing and data handling. Keep sources explicit in the UI. Test response parity, both token sides, rounding, 429, timeout, stale data and outages from the hosted environment. For a public beta endpoint, start at no more than two refreshes per minute across the whole service, preserve the persistent ledger and per-network controls, isolate cache entries by provider and respect any lower provider limit. Never forward an Analyst header to a public endpoint. Make the change only after review. Revert to offline operation on failure.
