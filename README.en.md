# FraxTok — embedded ad skipper

[Русский](README.md) · [Releases](https://github.com/bombarocket/fraxtok/releases/latest) · [Changelog](CHANGELOG.md)

FraxTok is a TikTok 47.9.3 build based on the TikTok You 5.2 mod, with the `dev.aiskip` module. It is not an official TikTok You build and is not affiliated with its authors; the base mod's features are kept, its links, donations and server calls are removed. Before v33 this build was called TikTok You. It finds ads that creators put inside their own videos — a VPN read, a casino or case-opening site, a Telegram bot, an "easy money" scheme — marks them on the seek bar and skips them.

Regular ad blockers can't see these: they are part of the video, not TikTok ads.

## What is different

Other TikTok mods only remove TikTok's own ad posts from the feed. FraxTok keeps that (from the base mod) and also finds ads inside regular videos and skips them. The mod is free, with no paid features.

## What it detects

- spoken sponsor reads: "link in bio", "use my promo code", "join the bot";
- pop-up banners over the video with "Open", "Play", "Claim" buttons;
- VPNs, Telegram bots and channels, casinos and betting, case/drop sites, crypto and earning schemes, game currency shops, marketplace items, loans, courses.

Asking viewers to follow the creator, reviews and edits are not treated as ads.

## Install

Requires Android 8.0+ on arm64-v8a.

1. Uninstall the official TikTok or another TikTok You build first (different signature).
2. Download the APK from the [latest release](https://github.com/bombarocket/fraxtok/releases/latest) and install it.
3. Profile → ☰ → Settings and privacy → Mod Settings → AI Ad Skipper.

Later releases from this repository install over the previous one and keep your login and settings. The mod checks for updates on start.

Since v42 most updates are light: only the FraxTok module (about 300 KB) is downloaded and it is active after TikTok restarts. The file is signed with the project key; the signature is checked after the download and on every start, and without it the update is not used. If a new version fails to start three times in a row, the mod goes back to the one in the APK. The full APK is needed only when TikTok itself or the libraries change.

## Modes

**No key** works right after installation. The mod reads TikTok's own subtitles and, where there are none, recognizes speech (Vosk) and banners (Tesseract) on the phone. Less accurate than with a key; the video is not sent anywhere.

**Gemini** gives the best results. Get a free key at [Google AI Studio](https://aistudio.google.com/apikey) (no card needed) and paste it into the mod settings; models rotate automatically when a quota runs out.

**OpenRouter** works the same way with free (`:free`) models from [OpenRouter](https://openrouter.ai/keys). Paid models are blocked in code.

The on-device check also kicks in when the cloud quota is exhausted.

Detected ads are skipped automatically by default; tap "Undo" if a skip was wrong. Turn off "Skip every detected ad" to auto-skip only segments with verified boundaries.

## Feed filters

Mod Settings → "Feed filters": hide videos labeled as AI-generated, shorter or longer than you want, or by chosen authors. Full counts and publication times are there too. If the filters would empty a whole page, the mod keeps it.

When a video is paused, “Text” copies what is on screen, the speech and the caption, and “Part 2” opens the next part by the same author. You can go back to the last video after the feed refreshes. Scrolling with volume or headset keys is off by default.

## History and followers

In the mod settings; both stay on the phone:

- Watch history: search by caption words or handle, up to 5000 videos. Off until you turn it on.
- Followers: who left the list since the last check and who doesn't follow back. Lists are requested from TikTok only when you tap "Check now", up to 3000 people. A person can also vanish without unfollowing, for example when the account is deleted.

## Ad reports

If an ad was missed, pause on it and tap the report button. If a skip was wrong, tap "Undo", then "Not an ad". After you confirm, the project's Google Form receives the report type, video ID, second and build number. No usernames, chats or keys. Up to 10 reports a day.

## Other

In the mod settings, "Privacy & chats":

- Exact "last active" time instead of "5 min ago" or "Today".
- PIN for chats.
- Private notes next to a person's @handle.
- Chat export: chat menu → "Export chat", last 50, 100, 500 messages or the whole chat, HTML and JSON in Download/FraxTok.
- Chat statistics, computed on the phone.
- Quiet saves (in "Ghost mode"): the video is saved on the phone only and the author is not notified. It will not appear in TikTok favourites.
- Friends button: opens the usual tab, or videos or stories of people you may know (set in "Feed filters").
- Your year: a picture about skipped ads and watched videos and another about chats, computed on the phone.
- Streaks: time left next to a grey or dead flame, plus a calendar with every deadline.
- Dictation in chats: speak and the mod types it into the input. Russian speech, recognised on the phone.
- Ask before liking an old video of someone you know.
- Block TikTok analytics (event log, screen time).
- Visit counter in "Profile views", counted since v34.
- Skip statistics: ads skipped and time saved, shared as a picture.
- Battery saver: heavy analysis waits when the battery is low.
- Streak renewal sends messages one by one with pauses.
- Required updates: a too-old version asks to update; the APK downloads through the system downloader.

## Shared ad list

Since v42 the mod downloads a [list](ads/base.txt) of ads already found once a day. If a video is in it, the ad is skipped at once, without analysis. The whole list is downloaded, so nobody learns which videos you watch.

Sharing your own finds is optional and asked once. If you agree, after a successful skip the project's Google Form receives the video ID, its length, the seconds and kind of the ad, and the build number. No nickname, account or phone data, up to 20 videos a day. Turn it off in the ad skipper settings. A mark enters the list after two reports.

## Privacy

The API key is stored only in the app's preferences on your device. In cloud mode, video clips, captions and the description go directly to the provider you chose (`generativelanguage.googleapis.com` or `openrouter.ai`). Offline mode makes no AI requests.

Once a day the mod downloads an empty `ping.txt` from this repository's `stats` release. GitHub counts downloads, so the counter's daily growth shows roughly how many installs are active. No identifiers or data are sent; turn it off with "Anonymous usage count" in the ad skipper settings.

Crash reports (since v35, always on): after a crash the next launch sends the crash type, build number, Android version, phone model and class/method names from the stack to the project's Google Form. Since v44 a freeze report also says where the main thread stopped, again only class, method and library names. No usernames, chats, tokens or keys. Up to 5 a day.

Every release APK is scanned for API keys and the signing key before it is published.

Using a modified client is against TikTok's terms and may get an account restricted.

## Source

- `src/dev/aiskip/` — the module: analysis (`Engine`), speech rules (`SpeechOffers`), model quote checks (`OfferProof`), banner OCR (`LocalVisual`, `LocalEvidence`), banner repeats (`BannerClone`), skip logic (`SkipPolicy`), UI (`ModUi`, `Timeline`), updates (`Updater`, `LightUpdate`, `Patch`, `Gate`), shared list (`AdBase`);
- `patcher/` — the DEX patch that loads the module into the app;
- `tools/` — builds and signs light updates, `ads/` — the ad list and the script that builds it;
- `tests/` — unit tests and the speech detector benchmark.

TikTok's own code is not in this repository; the built APK is published in Releases only. Tests compile against `android.jar` (API 36) plus the module's dependencies (Vosk, JNA, tess-two, isoparser); each test class has its own `main`.

Found an ad that was missed, or a false skip? Open an [issue](https://github.com/bombarocket/fraxtok/issues) with a link to the video and a timestamp.

## License

[MIT](LICENSE) for the module and patcher code in this repository. The TikTok You base mod belongs to its authors. The build bundles [Pine](https://github.com/canyie/pine) (Anti 996 License) with a bounded lock wait in its arm64 bridge, see `patcher/pine-fraxtok.patch`. Hooks go through stubs with the method's own signature (`HookStubs.java`, `patcher/stubs`), not through Pine's bridge.
