# firetv-voice

Custom voice search for Fire TV Stick that bypasses Alexa's accuracy limits.

```
Phone app (hold-to-talk)
   -> Whisper API (speech-to-text)
   -> Claude (transcript -> {action, app, query})
   -> Fire TV app over Wi-Fi (HTTP, auto-discovered via mDNS)
   -> Android intent / deep link (YouTube search, Netflix search, app launch, global search)
```

Two modules:

| Module   | Installs on | What it does |
|----------|-------------|--------------|
| `tv/`    | Fire TV Stick (sideload) | Tiny HTTP server on port 8765. Receives `{action, app, query}` and fires the matching intent — YouTube/Netflix search deep links, app launches, or Fire TV global search. Advertises itself on the LAN via mDNS (`_ftvvoice._tcp`). |
| `phone/` | Your Android phone | Hold-to-talk button. Records WAV -> OpenAI Whisper for transcription -> Claude (`claude-opus-4-8`) parses the intent -> sends the command to the stick. Works without an Anthropic key too (falls back to a rule-based parser). |

## Why the phone is the microphone

The Alexa Voice Remote's mic is reserved for Alexa at the OS level — third-party
apps can't read it, and the mic button can't be remapped. The phone (or a
Bluetooth headset) is the practical audio input.

## Build

1. Open the `firetv-voice` folder in **Android Studio** (it will generate the Gradle wrapper on first sync).
2. Build both APKs: `Build > Build App Bundle(s)/APK(s) > Build APK(s)`, or from a terminal:
   ```
   gradlew :tv:assembleDebug :phone:assembleDebug
   ```
   Outputs land in `tv/build/outputs/apk/debug/` and `phone/build/outputs/apk/debug/`.

## Install on the Fire TV Stick

1. On the stick: **Settings > My Fire TV > Developer Options** — enable **ADB Debugging** and **Apps from Unknown Sources**. Note the stick's IP under **Settings > My Fire TV > About > Network**.
2. From your PC (same Wi-Fi):
   ```
   adb connect <FIRETV_IP>:5555
   adb install tv/build/outputs/apk/debug/tv-debug.apk
   ```
3. Launch **FTV Voice Bridge** from Your Apps & Channels. It shows the IP/port it's listening on. Keep it in the foreground (or just relaunch it before a voice session — Fire OS kills background servers aggressively).

## Install on the phone

`adb install phone/build/outputs/apk/debug/phone-debug.apk` (or run from Android Studio).

In the app:
- **OpenAI API key** — required, used for Whisper transcription.
- **Anthropic API key** — optional but recommended; Claude fixes STT errors in titles and handles natural phrasing ("put on that show with the upside down"). Without it a simple rule parser handles "open X" / "play X on Y".
- **Fire TV IP** — usually auto-discovered; fill in manually if mDNS is blocked on your router.

Keys are stored in app-private SharedPreferences on your phone only.

## Try it

Hold the button and say:
- "Open YouTube"
- "Play Stranger Things on Netflix"
- "Search lo-fi study music on YouTube"
- "Search The Boys" (no app -> Fire TV global search)

## Notes & limits

- Netflix's search deep link works on most Fire OS builds; when it doesn't, the app opens Netflix instead.
- Playback control (pause/volume) isn't included — that needs input injection, which unprivileged apps can't do. Possible later via ADB-over-network from the TV app itself.
- The TV module's package map covers common apps (YouTube, Netflix, Prime, Spotify, Plex, Hotstar, SonyLIV, Zee5, MX Player, VLC, Kodi) and falls back to matching installed app labels.
- Latency budget: ~1s Whisper + ~1-2s Claude + LAN round trip. For faster parsing at slightly lower accuracy, change the model in `IntentParser.kt` to `claude-haiku-4-5`.
