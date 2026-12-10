#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP_DIR="/tmp/minab-web-assets"
PDFJS_VENDOR="$ROOT_DIR/app/src/main/assets/pdfjs/vendor"
RENDERER_VENDOR="$ROOT_DIR/app/src/main/assets/renderer/vendor"
FONT_RES="$ROOT_DIR/app/src/main/res/font"

echo "==> Preparing clean temporary npm workspace..."
rm -rf "$TMP_DIR"
mkdir -p "$TMP_DIR"
mkdir -p "$PDFJS_VENDOR/cmaps" "$PDFJS_VENDOR/standard_fonts"
mkdir -p "$RENDERER_VENDOR/katex/fonts" "$RENDERER_VENDOR/hljs" "$RENDERER_VENDOR/fonts"
mkdir -p "$FONT_RES"

cd "$TMP_DIR"
npm init -y >/dev/null 2>&1

echo "==> Installing pinned frontend & font packages..."
npm install --no-audit --no-fund \
  pdfjs-dist@4.10.38 \
  katex@0.16.21 \
  marked@15.0.7 \
  mermaid@11.4.1 \
  chart.js@4.4.8 \
  @highlightjs/cdn-assets@11.11.1 \
  vazirmatn@33.0.3

NM="$TMP_DIR/node_modules"

echo "==> Copying Mozilla PDF.js legacy build..."
cp "$NM/pdfjs-dist/legacy/build/pdf.min.mjs" "$PDFJS_VENDOR/pdf.min.mjs"
cp "$NM/pdfjs-dist/legacy/build/pdf.worker.min.mjs" "$PDFJS_VENDOR/pdf.worker.min.mjs"
cp "$NM/pdfjs-dist/web/pdf_viewer.css" "$PDFJS_VENDOR/pdf_viewer.css"
cp -R "$NM/pdfjs-dist/cmaps/." "$PDFJS_VENDOR/cmaps/"
cp -R "$NM/pdfjs-dist/standard_fonts/." "$PDFJS_VENDOR/standard_fonts/"

echo "==> Copying KaTeX..."
cp "$NM/katex/dist/katex.min.js" "$RENDERER_VENDOR/katex/katex.min.js"
cp "$NM/katex/dist/katex.min.css" "$RENDERER_VENDOR/katex/katex.min.css"
cp "$NM/katex/dist/contrib/auto-render.min.js" "$RENDERER_VENDOR/katex/auto-render.min.js"
cp "$NM/katex/dist/fonts/"*.woff2 "$RENDERER_VENDOR/katex/fonts/"

echo "==> Copying Marked, Mermaid, Chart.js, Highlight.js..."
cp "$NM/marked/marked.min.js" "$RENDERER_VENDOR/marked.min.js"
cp "$NM/mermaid/dist/mermaid.min.js" "$RENDERER_VENDOR/mermaid.min.js"
cp "$NM/chart.js/dist/chart.umd.js" "$RENDERER_VENDOR/chart.umd.js"
cp "$NM/@highlightjs/cdn-assets/highlight.min.js" "$RENDERER_VENDOR/hljs/highlight.min.js"
cp "$NM/@highlightjs/cdn-assets/styles/github.min.css" "$RENDERER_VENDOR/hljs/github.min.css"
cp "$NM/@highlightjs/cdn-assets/styles/github-dark.min.css" "$RENDERER_VENDOR/hljs/github-dark.min.css"

echo "==> Copying Vazirmatn fonts (Android res/font + WebView woff2)..."
cp "$NM/vazirmatn/fonts/ttf/Vazirmatn-Regular.ttf" "$FONT_RES/vazirmatn_regular.ttf"
cp "$NM/vazirmatn/fonts/ttf/Vazirmatn-Medium.ttf" "$FONT_RES/vazirmatn_medium.ttf"
cp "$NM/vazirmatn/fonts/ttf/Vazirmatn-SemiBold.ttf" "$FONT_RES/vazirmatn_semibold.ttf"
cp "$NM/vazirmatn/fonts/ttf/Vazirmatn-Bold.ttf" "$FONT_RES/vazirmatn_bold.ttf"
cp "$NM/vazirmatn/fonts/webfonts/Vazirmatn-Regular.woff2" "$RENDERER_VENDOR/fonts/Vazirmatn-Regular.woff2"
cp "$NM/vazirmatn/fonts/webfonts/Vazirmatn-Bold.woff2" "$RENDERER_VENDOR/fonts/Vazirmatn-Bold.woff2"

echo "==> Verifying all required assets exist..."
REQUIRED_FILES=(
  "$PDFJS_VENDOR/pdf.min.mjs"
  "$PDFJS_VENDOR/pdf.worker.min.mjs"
  "$PDFJS_VENDOR/pdf_viewer.css"
  "$RENDERER_VENDOR/katex/katex.min.js"
  "$RENDERER_VENDOR/katex/katex.min.css"
  "$RENDERER_VENDOR/katex/auto-render.min.js"
  "$RENDERER_VENDOR/marked.min.js"
  "$RENDERER_VENDOR/mermaid.min.js"
  "$RENDERER_VENDOR/chart.umd.js"
  "$RENDERER_VENDOR/hljs/highlight.min.js"
  "$RENDERER_VENDOR/hljs/github.min.css"
  "$RENDERER_VENDOR/hljs/github-dark.min.css"
  "$FONT_RES/vazirmatn_regular.ttf"
  "$FONT_RES/vazirmatn_medium.ttf"
  "$FONT_RES/vazirmatn_semibold.ttf"
  "$FONT_RES/vazirmatn_bold.ttf"
  "$RENDERER_VENDOR/fonts/Vazirmatn-Regular.woff2"
  "$RENDERER_VENDOR/fonts/Vazirmatn-Bold.woff2"
)

for f in "${REQUIRED_FILES[@]}"; do
  if [ ! -f "$f" ]; then
    echo "ERROR: Missing expected asset: $f" >&2
    exit 1
  fi
done

echo "==> All web and font assets fetched and verified successfully."
