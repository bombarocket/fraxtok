# TikTok You — embedded ad skipper

[Русский](README.md) · [Releases](https://github.com/bombarocket/tiktok-you-updates/releases/latest) · [Changelog](CHANGELOG.md)

`dev.aiskip` is a module for TikTok You 5.2 (TikTok 47.9.3). It finds ads that creators put inside their own videos — a VPN read, a casino or case-opening site, a Telegram bot, an "easy money" scheme — marks them on the seek bar and skips them.

Regular ad blockers can't see these: they are part of the video, not TikTok ads.

| Seek bar markers | Settings |
| :---: | :---: |
| <img src="assets/timeline-skip.png" width="300" alt="Green ad markers on the seek bar"> | <img src="assets/mod-settings.png" width="380" alt="Mod settings"> |

## What it detects

- spoken sponsor reads: "link in bio", "use my promo code", "join the bot";
- pop-up banners over the video with "Open", "Play", "Claim" buttons;
- VPNs, Telegram bots and channels, casinos and betting, case/drop sites, crypto and earning schemes, game currency shops, marketplace items, loans, courses.

Asking viewers to follow the creator, reviews and edits are not treated as ads.

## Install

Requires Android 8.0+ on arm64-v8a.

1. Uninstall the official TikTok or another TikTok You build first (different signature).
2. Download `TikTok_You-5.2-47.9.3.apk` from the [latest release](https://github.com/bombarocket/tiktok-you-updates/releases/latest) and install it.
3. Profile → ☰ → Settings and privacy → Mod Settings → AI Ad Skipper.

Later releases from this repository install over the previous one and keep your login and settings. The mod checks for updates on start.

## Modes

**Gemini** gives the best results. Get a free key at [Google AI Studio](https://aistudio.google.com/apikey) (no card needed) and paste it into the mod settings; models rotate automatically when a quota runs out.

**OpenRouter** works the same way with free (`:free`) models from [OpenRouter](https://openrouter.ai/keys). Paid models are blocked in code.

**Offline** runs Vosk speech recognition and Tesseract OCR on the phone. Less accurate, but nothing leaves the device. It also kicks in automatically when the cloud quota is exhausted.

Detected ads are skipped automatically by default; tap "Undo" if a skip was wrong. Turn off "Skip every detected ad" to auto-skip only segments with verified boundaries.

## Privacy

The API key is stored only in the app's preferences on your device. In cloud mode, video clips, captions and the description go directly to the provider you chose (`generativelanguage.googleapis.com` or `openrouter.ai`). Offline mode makes no AI requests.

Every release APK is scanned for API keys and the signing key before it is published.

Using a modified client is against TikTok's terms and may get an account restricted.

## Source

- `src/dev/aiskip/` — the module: analysis (`Engine`), speech rules (`SpeechOffers`), model quote checks (`OfferProof`), banner OCR (`LocalVisual`, `LocalEvidence`), banner repeats (`BannerClone`), skip logic (`SkipPolicy`), UI (`ModUi`, `Timeline`), updater (`Updater`);
- `patcher/` — the DEX patch that loads the module into the app;
- `tests/` — unit tests and the speech detector benchmark.

TikTok's own code is not in this repository; the built APK is published in Releases only. Tests compile against `android.jar` (API 36) plus the module's dependencies (Vosk, JNA, tess-two, isoparser); each test class has its own `main`.

Found an ad that was missed, or a false skip? Open an [issue](https://github.com/bombarocket/tiktok-you-updates/issues) with a link to the video and a timestamp.

## License

[MIT](LICENSE) for the module and patcher code in this repository.
