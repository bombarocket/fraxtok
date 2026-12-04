# TikTok You — AI Embedded Ad Skipper (`v30`)

[![Latest Release](https://img.shields.io/github/v/release/bombarocket/tiktok-you-updates?label=Release&color=10b981)](https://github.com/bombarocket/tiktok-you-updates/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(arm64--v8a)-3ddc84)](#compatibility--requirements)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

An open-source AI & on-device embedded-ad skipper module (`dev.aiskip`) integrated into **TikTok You 5.2 (`47.9.3`)**.  
Automatically detects and skips spoken sponsor integrations, promo-code callouts, and silent popup banners while keeping all original mod features intact.

> **[Download Latest APK (v30)](https://github.com/bombarocket/tiktok-you-updates/releases/latest)** · **[Follow @fraspix1 on TikTok](https://www.tiktok.com/@fraspix1)** · **[Читать на русском ↓](#русская-версия)**

---

## Screenshots

| Timeline Skip Markers (`v30`) | Mod Settings Entry |
| :---: | :---: |
| <img src="assets/timeline-skip.png" width="320" alt="Timeline green ad-skip markers"> | <img src="assets/mod-settings.png" width="420" alt="TikTok You Mod Settings with AI Ad Skipper"> |
| *Green timeline ticks show detected sponsor segments (`BannerClone` + AI/local skip).* | *Mod Settings → AI Ad Skipper (`Автопропуск рекламы`).* |

---

## Key Features

- **Multi-Stage Ad & Silent Banner Detection:**
  - **Spoken Sponsorships & Metadata Anchors:** Extracts `@handles`, `t.me/` links, domains, and promo codes from video descriptions, matches distorted auto-captions via Levenshtein/phonetic similarity, scores 3-class triggers (CTA / Platform / Offer) in sliding windows, and snaps boundaries to audio RMS pauses.
  - **Silent Popup Banners & Visual Cloning (`BannerClone`):** Detects animated/static overlay banners (VPNs, case-opening/skin-trading sites, Telegram bots, marketplaces) and locally clones repeated banners across long videos (`>2 min`) with binary-searched boundaries — saving API quota.
  - **Multi-Ad & False-Positive Protection:** Supports multiple ad breaks per video, suppresses hook false positives in the first 3–4 seconds, rejects bare brand mentions, and includes an instant **Undo** chip.
- **Multiple Providers + True Offline Mode:**
  - **Google Gemini (Free Tier):** Automatic model rotation (`gemini-3.1-flash-lite`, `gemini-3.5-flash-lite`, `gemini-3.5-flash`, `gemini-3-flash-preview`, etc.) on rate limits (`429`/`503`).
  - **OpenRouter (`:free`):** Live list of free multimodal models (`:free` only — paid models are blocked in code).
  - **Offline Mode (No Internet / No API):** Built-in Russian **Vosk** speech model + on-device **Tesseract** banner OCR + local visual repeat cloning.
- **Bilingual UI (English & Russian):** Automatically matches your Android system language.
- **In-App Updater:** Checks `version.json` on startup and manually via **Status → Check for updates**.

---

## Compatibility & Requirements

| Requirement | Details |
| :--- | :--- |
| **OS** | Android **8.0+** (API 26+) |
| **Architecture** | `arm64-v8a` (64-bit ARM devices) |
| **Base App** | TikTok You `5.2` (TikTok `47.9.3`, `versionCode 2024709030`) |
| **Signing Key** | Clean local release key (first-time install requires uninstalling official TikTok or another author's mod; future releases from this repo update in-place) |

---

## Installation & Setup

1. **First-time install:** Uninstall the official TikTok app or any other TikTok You build first (different signing key). Future updates from this repository install cleanly over each other without losing login or settings.
2. **Download & install** `TikTok_You-5.2-47.9.3.apk` from [Releases](https://github.com/bombarocket/tiktok-you-updates/releases/latest).
3. **Optional — Add a free API key (recommended for maximum accuracy):**
   - Get a free key at [Google AI Studio](https://aistudio.google.com/apikey) (no card required) or [OpenRouter](https://openrouter.ai/keys).
   - Open TikTok → **Profile → ☰ → Settings and privacy → Mod Settings › → AI Ad Skipper → API Key**.
   - Paste your key and tap **Test key & refresh models**.
4. **Or run 100% offline:** Enable **Offline only: no API** in **Local check** settings to rely purely on Vosk + Tesseract OCR + visual heuristics.

---

## Security, Privacy & Disclaimers

- **What data leaves your device?**
  - **Offline-only mode:** Nothing is sent to any AI provider.
  - **Cloud mode (Gemini / OpenRouter):** Only when you configure your own API key, sampled video frames/clips, captions, and video description text are sent directly from your device to your chosen provider (`generativelanguage.googleapis.com` or `openrouter.ai`) for ad-boundary analysis.
  - **API Key Storage:** Stored locally in private Android `SharedPreferences` on your device and never transmitted elsewhere.
- **No Embedded Secrets:** Every release APK is scanned before publishing to verify zero personal API keys or signing secrets are included.
- **Third-Party Client Risk:** Modifying or using third-party TikTok clients may violate platform Terms of Service and carries inherent account-restriction risks. Use at your own risk.

---

## Open-Source Structure

This repository contains the **open-source `dev.aiskip` AI-Skipper module, DEX/native patcher, and unit benchmark** (proprietary TikTok APK code is not hosted in git; compiled APKs are distributed only in [Releases](https://github.com/bombarocket/tiktok-you-updates/releases)):

- [`src/dev/aiskip/`](src/dev/aiskip/) — Core AI skipper engine, `BannerClone`, `SpeechOffers`, `OfflineSpeech`, `Timeline`, `ModUi`, `Updater`, `Bridge`
- [`patcher/`](patcher/) — `PatchDex.java` & `PatchHookBridge.java` (Pine hook integration)
- [`tests/`](tests/) — `SpeechBenchmark.java` (local Precision/Recall benchmark)

---

<a name="русская-версия"></a>
## Русская версия

### Что это такое
Открытый модуль автопропуска встроенной рекламы (`dev.aiskip`) на базе **TikTok You 5.2 (`47.9.3`)**.  
Находит и перематывает как **голосовые спонсорские интеграции**, так и **немые всплывающие баннеры** (VPN, кейсы/скины, Telegram-боты, маркетплейсы), оставляя на таймлайне зелёные метки и кнопку быстрого возврата (**Отменить**).

### Совместимость
- **Android:** 8.0 и выше
- **Архитектура:** `arm64-v8a` (64-битные устройства)
- **База:** TikTok You `5.2` (`47.9.3`)

### Установка и настройка
1. **Перед первой установкой** удалите официальный TikTok или чужой мод TikTok You (у сборок разная подпись). Все следующие версии из этого репозитория ставятся **поверх без потери входа и настроек**.
2. Скачайте свежий APK со страницы [Releases](https://github.com/bombarocket/tiktok-you-updates/releases/latest) и установите.
3. **Бесплатный ключ Gemini (для максимальной точности):**
   - Получите бесплатный ключ на [Google AI Studio](https://aistudio.google.com/apikey) (карта не нужна).
   - Откройте **Профиль → ☰ → Настройки и конфиденциальность → Настройки мода › → Автопропуск рекламы → Ключ API**, вставьте ключ и нажмите **Проверить модели и подключение**.
4. **Офлайн-режим (без интернета и API):** в разделе **Локальная проверка** можно включить **Только локально: без API** — на устройстве работают встроенная русская модель речи **Vosk**, распознавание баннеров **Tesseract OCR** и локальное клонирование повторяющихся баннеров (`BannerClone`).

### Безопасность и предупреждения
- **Приватность:** ваш API-ключ хранится только локально на устройстве. При облачной проверке на серверы Google Gemini или OpenRouter отправляются только фрагменты видео/кадры, субтитры и описание ролика. В офлайн-режиме запросы к AI вообще не отправляются.
- **Риски аккаунта:** использование модифицированных клиентов сторонних сервисов может нарушать правила платформы и теоретически вести к ограничениям аккаунта. Используйте на свой страх и риск.
