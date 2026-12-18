# Changelog

## v9.0.0
- **Flagship Visuals, Audio & Multimodal Chat:**
  - Added animated **CyberGridView** neural grid & ambient particle backdrop in `MainActivity`.
  - Upgraded the floating overlay to a live rotating **Mini Arc Reactor Orb** (`MiniReactorOrbView`) with state-reactive accent colors.
  - Added synthesized sci-fi HUD sound effects (`JarvisSfx` + `assets/sfx/*.wav`) with a Settings toggle.
  - Added native **Markdown & Code Block Renderer** (`MarkdownRenderer`) supporting headings, bold, inline code, and syntax-tinted code cards with `Copy` and `Run ▶` actions.
  - Added **Multi-Session Chat History** (`ChatSessionStore` + `☰` drawer) and **Vision Attachment** (`+` Gallery image or Live Screen Snap).
  - Generated a new 512×512 glowing Arc Reactor app icon.

## v8.5.0
- **Dev Agent & Interactive Root Terminal (`CodingAgent`):**
  - Added optional 3-mode HUD switcher: **Chat** | **Dev Agent** | **Terminal**.
  - **Dev Agent:** Multi-step autonomous `Think -> Tool -> Observe` loop (`list_dir`, `read_file`, `write_file`, `edit_file`, `search_code`, `run_shell`, `web_search`) with live tool execution cards, workspace picker, optional confirmation gate, `STOP` button, and model attribution badge.
  - **Interactive Terminal:** Built-in Root (`su`) / ADB shell console with `JetBrains Mono` output, `cd` directory tracking, and quick command pills.
  - Added **Dev Agent & Root Terminal** controls in `Settings -> System`.

## v8.4.0
- **Flagship UI & UX Redesign (`JarvisUi`):**
  - Integrated custom **Plus Jakarta Sans** and **JetBrains Mono** typography alongside a 12-icon `VectorDrawable` pack.
  - Replaced default radio/switch controls with tactile `OptionGroup` cards, custom pill toggles, ripple feedback, and micro-haptics.
  - Added **Suggested Actions** starter cards, live `Thinking...` indicator, one-tap `Copy` / `Speak` pills on chat bubbles, and a **1-Tap Quick Neural Engine Switcher** in the HUD header.
  - Redesigned Settings into 5 smooth animated tabs (`Neural`, `System`, `Voice`, `Orb`, `Security`) with automatic preference persistence, API key masking (`Show` / `Paste`), and custom glassmorphic modals across the entire app.

## v8.3.0
- **AndroDive Engine** (Android-native Skydive / DeskDive autonomous control):
  - Persistent `su` / In-App ADB shell pipe (`AndroDiveEngine.fastExec`) for low-latency input dispatch.
  - Hybrid Vision + UI-Tree screen capture with real-time `ms` latency tracking and automatic Live HUD exclusion.
  - Mandatory `Confirm action?` safety gate (`AndroDiveEngine.requestHumanConfirm`) for destructive actions, unbypassable by AI or MCP.
  - Instant `STOP` emergency abort on the Live Action HUD.
  - **System Doctor & Latency Bench** (`RUN ANDRODIVE DOCTOR & BENCH`) in Settings.
  - **Local MCP JSON-RPC Server** (`127.0.0.1:8765`, `AndroDiveMcpServer`) exposing `doctor`, `capture`, `tap`, `swipe`, `type`, `key`, and `stop` tools.

## v8.2.0
- Added AES-256-GCM encrypted secondary DEX vault (`VaultLoader` + `InMemoryDexClassLoader`) triggered via 7 rapid taps on the Settings header.
- Updated `build.sh` with automated secondary DEX compilation and encryption (`EncryptVault`).

## v8.1.0
- Added Multi-Provider AI Neural Core router supporting Free Unlimited AI, Google Gemini, OpenAI ChatGPT, Anthropic Claude, xAI Grok, DeepSeek, Alibaba Qwen, Groq, OpenRouter, and custom OpenAI-compatible endpoints.
- Added per-provider API key and model persistence, quick preset chips, auto-fallback to Free Unlimited AI, and connection testing.

## v8.0.0
- Added pure-Java In-App Wireless ADB TCP client (`AdbBridge`) for non-rooted devices (`uid=2000` shell access without external helper apps).
- Added Privilege & Execution Engine switcher (`Auto`, `Root Only`, `Non-Root In-App ADB`) and setup wizard.
- Fixed Google Neural Voice Gallery selection to automatically activate local system TTS and remove the 12-voice cap.
