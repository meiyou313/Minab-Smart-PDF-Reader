# Changelog

## [0.1.3-beta] - 2026-12-11

- Fixed blank PDF display by giving the WebView explicit full-screen layout bounds and natural scrolling.
- Improved PDF page canvas scaling and resize handling across Android WebView versions.
- Added an optional Native Fast PDF render engine toggle alongside the Smart text-selection reader.

## [0.1.2-beta] - 2026-12-10

- Fixed PDF rendering hang across Android WebViews using main-thread loading, worker Blob setup, and compatibility polyfills.
- Switched releases to a persistent signing keystore so future versions install directly over existing installations.
- Redesigned AI Providers screen with collapsible cards, live green key verification status, and an editable searchable model picker.
- Added diagnostic app & crash logger with filtering, key redaction, and `.txt` export.
- Added automatic and manual GitHub Releases update checker plus a quick Light/Dark toggle in the Library bar.

## [0.1.1-beta] - 2026-12-10

- Fixed blank PDF screen and reader freeze when opening documents from storage.
- Fixed file URI handling so document titles, page counts, and saved reading positions load reliably.
- Improved PDF streaming fallback for non-seekable storage providers and viewer initialization timing.
- Added loading indicator, error message display with retry button, and smoother page slider scrubbing.

## [0.1.0-beta] - 2026-12-10

- Initial public beta release of Minab Smart PDF Reader for Android.
- Added PDF library management with cover thumbnails, search, folders, favorites, and reading progress tracking.
- Added lazy-streaming PDF reader with accurate RTL/LTR text selection, full-text search, outline navigation, bookmarks, highlights, and reading color filters.
- Added rectangular region snipping tool for asking multimodal AI about formulas, charts, and scanned pages.
- Added customizable floating selection toolbar and full-featured AI result sheet with streaming, difficulty controls, and continuous follow-up chat.
- Added 18 built-in AI study actions, custom prompt template editing, and user-defined custom AI actions.
- Added offline rich response rendering for Markdown, LaTeX math, syntax-highlighted code, Mermaid diagrams, and interactive function charts with PNG export.
- Added multi-provider AI support (Google AI Studio Gemini, OpenAI, Anthropic Claude, OpenRouter, DeepSeek, Groq, and custom OpenAI-compatible servers) with Keystore-encrypted keys, fallback routing, and HTTP/SOCKS5 proxy support.
- Added spaced-repetition flashcard review with Anki export, Markdown note export, JSON backup/restore, and full Persian, English, and Arabic localization.
