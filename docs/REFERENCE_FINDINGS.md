# Reference findings — Madrid MBC

What this project took from a static analysis of Madrid MBC (`com.greenlionsoft.free.madrid`, version 8.22.4). The full report and the APK files stay out of Git (`docs/analysis/` is ignored). We copy ideas, not code, assets or private APIs.

## What we reuse as ideas

| Finding | What we do |
|---|---|
| One shared transit UI kit serves every mode; Metro has 18 mode-specific classes, Cercanías 9 | `:transit:kit` plus thin feature modules ([D3](DECISIONS.md)) |
| Single-activity Compose app with Koin | Same ([D1, D2](DECISIONS.md)) |
| Four Glance widgets refreshed by WorkManager | Same (F15) |
| Bike operators share one generic station model | Same (F17) |
| Journey planning runs on a server; the APK has no routing engine | Try on-device first ([D5](DECISIONS.md)) |
| A separate real-time backend function for each transit mode, Cercanías included | Use the operators' open feeds ([DATA_SOURCES.md](DATA_SOURCES.md)) |
| No offline transit database found in the APK | Cache static data ([D8](DECISIONS.md)) |

## What we avoid

- Five data-collection SDKs plus two ad networks ([D6](DECISIONS.md)).
- `allowBackup=true` without checking what gets backed up (F25-T4).
- A 1024-bit signing key (F25-T3).
- Calling another company's private backend.

## Limits

This was static analysis only: nobody ran the app or watched its traffic. Class names show that a feature exists, not how well it works.
