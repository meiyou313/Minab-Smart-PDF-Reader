const contentEl = document.getElementById('content');
const hljsThemeLink = document.getElementById('hljs-theme');
let pendingMarkdown = '';
let isStreamingMode = false;
let renderTimer = null;
let chartInstances = [];
let mermaidCounter = 0;

if (window.mermaid) {
  mermaid.initialize({ startOnLoad: false, securityLevel: 'strict', theme: 'default' });
}

function escapeHtml(s) {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

function renderAll(markdown, isStreaming) {
  contentEl.innerHTML = marked.parse(markdown || '');

  // Protect & render math with KaTeX
  if (window.renderMathInElement) {
    try {
      renderMathInElement(contentEl, {
        delimiters: [
          { left: '$$', right: '$$', display: true },
          { left: '$', right: '$', display: false },
          { left: '\\(', right: '\\)', display: false },
          { left: '\\[', right: '\\]', display: true }
        ],
        throwOnError: false
      });
    } catch (_) {}
  }

  // Syntax highlight standard code blocks
  if (window.hljs) {
    contentEl.querySelectorAll('pre code').forEach((block) => {
      const cls = block.className || '';
      if (!cls.includes('language-mermaid') && !cls.includes('language-chartjs')) {
        hljs.highlightElement(block);
      }
    });
  }

  // Only render Mermaid & Chart.js once streaming finishes (prevents flicker/syntax errors on half-blocks)
  if (!isStreaming) {
    renderVisualBlocks();
  }
  reportHeight();
}

function destroyCharts() {
  chartInstances.forEach((c) => { try { c.destroy(); } catch (_) {} });
  chartInstances = [];
}

async function renderVisualBlocks() {
  destroyCharts();

  // Mermaid blocks
  const mermaidBlocks = contentEl.querySelectorAll('pre code.language-mermaid');
  for (const codeEl of mermaidBlocks) {
    const pre = codeEl.parentElement;
    const source = codeEl.textContent || '';
    const card = document.createElement('div');
    card.className = 'visual-card';
    const id = `mmd-${++mermaidCounter}`;

    card.innerHTML = `<div class="visual-toolbar"><span>Diagram</span><button class="save-png-btn">Save PNG</button></div><div class="mermaid" id="${id}"></div>`;
    pre.replaceWith(card);

    try {
      const { svg } = await mermaid.render(`${id}-svg`, source);
      const host = card.querySelector('.mermaid');
      host.innerHTML = svg;
      card.querySelector('.save-png-btn').onclick = () => exportSvgAsPng(host.querySelector('svg'));
    } catch (e) {
      card.querySelector('.mermaid').innerHTML = `<pre>${escapeHtml(source)}</pre>`;
    }
  }

  // Chart.js blocks (includes Kotlin-evaluated mathplot blocks)
  const chartBlocks = contentEl.querySelectorAll('pre code.language-chartjs');
  for (const codeEl of chartBlocks) {
    const pre = codeEl.parentElement;
    const rawJson = codeEl.textContent || '{}';
    const card = document.createElement('div');
    card.className = 'visual-card';
    card.innerHTML = `<div class="visual-toolbar"><span>Chart</span><button class="save-png-btn">Save PNG</button></div><canvas></canvas>`;
    pre.replaceWith(card);

    try {
      const cfg = JSON.parse(rawJson);
      const canvas = card.querySelector('canvas');
      const chart = new Chart(canvas.getContext('2d'), cfg);
      chartInstances.push(chart);
      card.querySelector('.save-png-btn').onclick = () => {
        const dataUrl = canvas.toDataURL('image/png');
        window.MinabRendererBridge?.onSavePng(dataUrl);
      };
    } catch (e) {
      card.querySelector('canvas').replaceWith(Object.assign(document.createElement('pre'), { textContent: rawJson }));
    }
  }
}

function exportSvgAsPng(svgEl) {
  if (!svgEl) return;
  const xml = new XMLSerializer().serializeToString(svgEl);
  const svgBlob = new Blob([xml], { type: 'image/svg+xml;charset=utf-8' });
  const url = URL.createObjectURL(svgBlob);
  const img = new Image();
  img.onload = () => {
    const rect = svgEl.getBoundingClientRect();
    const w = Math.max(Math.ceil(rect.width * 2), 600);
    const h = Math.max(Math.ceil(rect.height * 2), 400);
    const canvas = document.createElement('canvas');
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext('2d');
    ctx.fillStyle = '#ffffff';
    ctx.fillRect(0, 0, w, h);
    ctx.drawImage(img, 0, 0, w, h);
    URL.revokeObjectURL(url);
    window.MinabRendererBridge?.onSavePng(canvas.toDataURL('image/png'));
  };
  img.src = url;
}

function reportHeight() {
  requestAnimationFrame(() => {
    const h = Math.max(document.body.scrollHeight, contentEl.scrollHeight, 120);
    window.MinabRendererBridge?.onContentHeightChanged(h);
  });
}

window.MinabRenderer = {
  setTheme(themeName, fontSizePx) {
    document.body.classList.remove('dark', 'amoled', 'sepia');
    let mermaidTheme = 'default';
    let hljsFile = 'github.min.css';
    if (themeName === 'DARK') {
      document.body.classList.add('dark');
      mermaidTheme = 'dark';
      hljsFile = 'github-dark.min.css';
    } else if (themeName === 'AMOLED') {
      document.body.classList.add('amoled');
      mermaidTheme = 'dark';
      hljsFile = 'github-dark.min.css';
    } else if (themeName === 'SEPIA') {
      document.body.classList.add('sepia');
    }
    hljsThemeLink.href = `https://appassets.androidplatform.net/assets/renderer/vendor/hljs/${hljsFile}`;
    document.documentElement.style.setProperty('--font-scale', `${fontSizePx || 15}px`);
    if (window.mermaid) {
      mermaid.initialize({ startOnLoad: false, securityLevel: 'strict', theme: mermaidTheme });
    }
  },

  updateMarkdown(markdown, isStreaming) {
    pendingMarkdown = markdown || '';
    isStreamingMode = !!isStreaming;
    clearTimeout(renderTimer);
    if (!isStreamingMode) {
      renderAll(pendingMarkdown, false);
    } else {
      renderTimer = setTimeout(() => renderAll(pendingMarkdown, true), 90);
    }
  }
};
