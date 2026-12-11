import * as pdfjsLib from 'https://appassets.androidplatform.net/assets/pdfjs/vendor/pdf.min.mjs';

const WORKER_ASSET_URL =
  'https://appassets.androidplatform.net/assets/pdfjs/vendor/pdf.worker.min.mjs';
const WORKER_POLYFILL = `if(typeof Promise.withResolvers!=='function'){Promise.withResolvers=function(){let resolve,reject;const promise=new Promise((res,rej)=>{resolve=res;reject=rej;});return{promise,resolve,reject};};}\nif(typeof Array.prototype.at!=='function'){Array.prototype.at=function(n){n=Math.trunc(n)||0;if(n<0)n+=this.length;if(n<0||n>=this.length)return undefined;return this[n];};}\n`;

let workerBlobUrl = null;
let workerInitPromise = null;

async function ensureWorkerReady() {
  if (workerBlobUrl) return workerBlobUrl;
  if (!workerInitPromise) {
    workerInitPromise = (async () => {
      try {
        const resp = await window.fetch(WORKER_ASSET_URL);
        if (!resp.ok) throw new Error(`Worker fetch HTTP ${resp.status}`);
        const code = await resp.text();
        const blob = new Blob([WORKER_POLYFILL, code], { type: 'application/javascript' });
        workerBlobUrl = URL.createObjectURL(blob);
        pdfjsLib.GlobalWorkerOptions.workerSrc = workerBlobUrl;
        bridgeLog('INFO', 'workerReady via Blob URL');
      } catch (err) {
        pdfjsLib.GlobalWorkerOptions.workerSrc = WORKER_ASSET_URL;
        bridgeLog('WARN', `Worker Blob fallback: ${err?.message || err}`);
      }
      return pdfjsLib.GlobalWorkerOptions.workerSrc;
    })();
  }
  return workerInitPromise;
}

const container = document.getElementById('viewer-container');
const pagesWrapper = document.getElementById('pages-wrapper');

let pdfDoc = null;
let currentPage = 1;
let currentScale = 1.0;
let baseFitScale = 1.0;
let rotationDeg = 0;
let scrollMode = 'VERTICAL';
let zoomMode = 'FIT_WIDTH';
let observer = null;
const renderedPages = new Map();
const pageContainers = [];
let searchMatches = [];
let activeMatchIndex = -1;
let selectionDebounce = null;
let lastTapTime = 0;
let touchStartPoint = null;

function notifyBridge(fn, ...args) {
  try {
    if (window.MinabPdfBridge && typeof window.MinabPdfBridge[fn] === 'function') {
      window.MinabPdfBridge[fn](...args);
    }
  } catch (e) {
    console.error('Bridge error:', fn, e);
  }
}

function bridgeLog(level, message) {
  notifyBridge('onLog', String(level), String(message));
}

window.addEventListener('error', (event) => {
  const msg = event?.message || 'PDF viewer script error';
  bridgeLog('ERROR', `window.error: ${msg}`);
  if (!pdfDoc) {
    notifyBridge('onLoadError', msg);
  }
});

window.addEventListener('unhandledrejection', (event) => {
  const msg = event?.reason?.message || String(event?.reason || 'PDF load rejected');
  bridgeLog('ERROR', `unhandledrejection: ${msg}`);
  if (!pdfDoc) {
    notifyBridge('onLoadError', msg);
  }
});

function getCssScaleForViewport(viewportWidth, viewportHeight) {
  const cw = container.clientWidth || window.innerWidth || 360;
  const ch = container.clientHeight || window.innerHeight || 640;
  const availW = Math.max(cw - 16, 200);
  const availH = Math.max(ch - 24, 200);
  if (zoomMode === 'FIT_PAGE') {
    return Math.min(availW / viewportWidth, availH / viewportHeight);
  }
  return availW / viewportWidth;
}

/**
 * Fetches PDF range chunks on the main thread so WebViewClient.shouldInterceptRequest
 * intercepts 100% reliably even on Android devices where Web Workers bypass shouldInterceptRequest.
 */
class MainThreadRangeTransport extends pdfjsLib.PDFDataRangeTransport {
  constructor(length, initialData, pdfUrl) {
    super(length, initialData);
    this.pdfUrl = pdfUrl;
  }

  async requestDataRange(begin, end) {
    try {
      const resp = await window.fetch(this.pdfUrl, {
        headers: { Range: `bytes=${begin}-${end - 1}` }
      });
      if (!resp.ok && resp.status !== 206) {
        throw new Error(`Range HTTP ${resp.status}`);
      }
      const buf = await resp.arrayBuffer();
      this.onDataRange(begin, new Uint8Array(buf));
    } catch (err) {
      bridgeLog('ERROR', `Range fetch ${begin}-${end} failed: ${err?.message || err}`);
    }
  }
}

async function createMainThreadPdfSource(url) {
  const common = {
    cMapUrl: 'https://appassets.androidplatform.net/assets/pdfjs/vendor/cmaps/',
    cMapPacked: true,
    standardFontDataUrl: 'https://appassets.androidplatform.net/assets/pdfjs/vendor/standard_fonts/',
    useSystemFonts: true
  };

  let contentLength = 0;
  let supportsRange = false;
  try {
    const headResp = await window.fetch(url, { method: 'HEAD' });
    if (headResp.ok) {
      contentLength = Number(headResp.headers.get('Content-Length') || '0');
      const acceptRanges = headResp.headers.get('Accept-Ranges') || '';
      supportsRange = acceptRanges.toLowerCase().includes('bytes') && contentLength > 0;
    }
  } catch (e) {
    bridgeLog('WARN', `HEAD check skipped: ${e?.message || e}`);
  }

  const STREAM_THRESHOLD = 20 * 1024 * 1024; // 20 MB
  if (supportsRange && contentLength > STREAM_THRESHOLD) {
    bridgeLog('INFO', `Streaming large PDF (${contentLength} bytes) via MainThreadRangeTransport`);
    const initialEnd = Math.min(contentLength - 1, 262143);
    const firstResp = await window.fetch(url, {
      headers: { Range: `bytes=0-${initialEnd}` }
    });
    if (firstResp.status === 206) {
      const firstBuf = new Uint8Array(await firstResp.arrayBuffer());
      const transport = new MainThreadRangeTransport(contentLength, firstBuf, url);
      return { ...common, length: contentLength, range: transport };
    }
  }

  bridgeLog('INFO', `Fetching PDF bytes on main thread (${contentLength || 'unknown'} bytes)`);
  const resp = await window.fetch(url);
  if (!resp.ok) {
    throw new Error(`PDF fetch failed: HTTP ${resp.status}`);
  }
  const buffer = await resp.arrayBuffer();
  bridgeLog('INFO', `Fetched ${buffer.byteLength} PDF bytes`);
  return { ...common, data: new Uint8Array(buffer) };
}

async function renderPage(pageNum) {
  if (!pdfDoc || renderedPages.get(pageNum) === 'rendering' || renderedPages.get(pageNum) === 'done') {
    return;
  }
  const pageDiv = pageContainers[pageNum - 1];
  if (!pageDiv) return;
  renderedPages.set(pageNum, 'rendering');

  try {
    const page = await pdfDoc.getPage(pageNum);
    const unscaled = page.getViewport({ scale: 1.0, rotation: rotationDeg });
    baseFitScale = getCssScaleForViewport(unscaled.width, unscaled.height);
    const effectiveScale = baseFitScale * currentScale;
    const viewport = page.getViewport({ scale: effectiveScale, rotation: rotationDeg });

    pageDiv.style.width = `${Math.floor(viewport.width)}px`;
    pageDiv.style.height = `${Math.floor(viewport.height)}px`;

    let canvas = pageDiv.querySelector('canvas');
    if (!canvas) {
      canvas = document.createElement('canvas');
      pageDiv.prepend(canvas);
    }

    const dpr = Math.min(window.devicePixelRatio || 1, 2.0);
    canvas.width = Math.floor(viewport.width * dpr);
    canvas.height = Math.floor(viewport.height * dpr);
    canvas.style.width = `${Math.floor(viewport.width)}px`;
    canvas.style.height = `${Math.floor(viewport.height)}px`;

    const ctx = canvas.getContext('2d');
    const transform = dpr !== 1 ? [dpr, 0, 0, dpr, 0, 0] : null;

    await page.render({ canvasContext: ctx, viewport, transform }).promise;

    let textLayerDiv = pageDiv.querySelector('.textLayer');
    if (!textLayerDiv) {
      textLayerDiv = document.createElement('div');
      textLayerDiv.className = 'textLayer';
      pageDiv.appendChild(textLayerDiv);
    }
    textLayerDiv.innerHTML = '';
    textLayerDiv.style.setProperty('--scale-factor', String(effectiveScale));
    textLayerDiv.style.setProperty('--total-scale-factor', String(effectiveScale));

    const textContentSource = await page.getTextContent();
    const textLayer = new pdfjsLib.TextLayer({
      textContentSource,
      container: textLayerDiv,
      viewport
    });
    await textLayer.render();

    renderedPages.set(pageNum, 'done');
    if (pageNum === 1) {
      bridgeLog('INFO', `pageRendered(1) vw=${Math.floor(viewport.width)} vh=${Math.floor(viewport.height)} cw=${canvas.width} ch=${canvas.height} win=${window.innerWidth}x${window.innerHeight}`);
    }
  } catch (err) {
    renderedPages.delete(pageNum);
    bridgeLog('ERROR', `Page ${pageNum} render error: ${err?.message || err}`);
  }
}

function unloadDistantPages(centerPage) {
  for (const [pageNum, state] of renderedPages.entries()) {
    if (state === 'done' && Math.abs(pageNum - centerPage) > 4) {
      const div = pageContainers[pageNum - 1];
      if (div) {
        const canvas = div.querySelector('canvas');
        if (canvas) {
          canvas.width = 0;
          canvas.height = 0;
          canvas.remove();
        }
        const tl = div.querySelector('.textLayer');
        if (tl) tl.innerHTML = '';
      }
      renderedPages.delete(pageNum);
    }
  }
}

function setupObserver() {
  if (observer) observer.disconnect();
  observer = new IntersectionObserver(
    (entries) => {
      let bestPage = currentPage;
      let bestRatio = 0;
      for (const entry of entries) {
        const pageNum = Number(entry.target.dataset.pageNumber);
        if (entry.isIntersecting) {
          renderPage(pageNum);
          if (pageNum + 1 <= (pdfDoc?.numPages || 0)) renderPage(pageNum + 1);
          if (entry.intersectionRatio > bestRatio) {
            bestRatio = entry.intersectionRatio;
            bestPage = pageNum;
          }
        }
      }
      if (bestRatio > 0 && bestPage !== currentPage) {
        currentPage = bestPage;
        notifyBridge('onPageChanged', currentPage, currentScale);
        unloadDistantPages(currentPage);
      }
    },
    { root: null, rootMargin: '600px 0px', threshold: [0.05, 0.35, 0.7] }
  );
  pageContainers.forEach((div) => observer.observe(div));
}

async function extractOutline() {
  if (!pdfDoc) return;
  try {
    const rawOutline = await pdfDoc.getOutline();
    if (!rawOutline || rawOutline.length === 0) {
      notifyBridge('onOutlineLoaded', '[]');
      return;
    }
    const flat = [];
    async function walk(items, level) {
      for (const item of items) {
        let pageNum = 1;
        try {
          let dest = item.dest;
          if (typeof dest === 'string') {
            dest = await pdfDoc.getDestination(dest);
          }
          if (Array.isArray(dest) && dest[0]) {
            const idx = await pdfDoc.getPageIndex(dest[0]);
            pageNum = idx + 1;
          }
        } catch (_) {}
        flat.push({ title: item.title || 'Section', pageNumber: pageNum, level });
        if (item.items && item.items.length > 0 && flat.length < 300) {
          await walk(item.items, level + 1);
        }
      }
    }
    await walk(rawOutline, 0);
    notifyBridge('onOutlineLoaded', JSON.stringify(flat));
  } catch (_) {
    notifyBridge('onOutlineLoaded', '[]');
  }
}

function updateScrollClasses() {
  container.classList.remove('scroll-vertical', 'scroll-horizontal', 'scroll-single');
  if (scrollMode === 'HORIZONTAL') {
    container.classList.add('scroll-horizontal');
  } else if (scrollMode === 'SINGLE_PAGE') {
    container.classList.add('scroll-single');
  } else {
    container.classList.add('scroll-vertical');
  }
  applySinglePageVisibility();
}

function applySinglePageVisibility() {
  pageContainers.forEach((div, idx) => {
    if (scrollMode === 'SINGLE_PAGE') {
      div.style.display = idx + 1 === currentPage ? 'block' : 'none';
    } else {
      div.style.display = 'block';
    }
  });
}

function rerenderVisible() {
  renderedPages.clear();
  pageContainers.forEach((div) => {
    const canvas = div.querySelector('canvas');
    if (canvas) canvas.remove();
    const tl = div.querySelector('.textLayer');
    if (tl) tl.innerHTML = '';
  });
  renderPage(currentPage);
  if (currentPage + 1 <= (pdfDoc?.numPages || 0)) renderPage(currentPage + 1);
  if (currentPage - 1 >= 1) renderPage(currentPage - 1);
}

document.addEventListener('selectionchange', () => {
  clearTimeout(selectionDebounce);
  selectionDebounce = setTimeout(() => {
    const sel = window.getSelection();
    const text = sel ? sel.toString().trim() : '';
    if (!text) {
      notifyBridge('onSelectionCleared');
      return;
    }
    let pageNum = currentPage;
    let surrounding = '';
    let leftRatio = 0.5;
    let topRatio = 0.4;
    let bottomRatio = 0.5;

    try {
      const range = sel.getRangeAt(0);
      const rect = range.getBoundingClientRect();
      const vw = Math.max(window.innerWidth, 1);
      const vh = Math.max(window.innerHeight, 1);
      leftRatio = Math.min(Math.max((rect.left + rect.width / 2) / vw, 0.05), 0.95);
      topRatio = Math.min(Math.max(rect.top / vh, 0.05), 0.9);
      bottomRatio = Math.min(Math.max(rect.bottom / vh, 0.1), 0.95);

      const node = range.commonAncestorContainer;
      const el = node.nodeType === 1 ? node : node.parentElement;
      const pageEl = el?.closest('.pdf-page-container');
      if (pageEl) {
        pageNum = Number(pageEl.dataset.pageNumber) || currentPage;
        const pageText = (pageEl.querySelector('.textLayer')?.textContent || '').replace(/\s+/g, ' ').trim();
        const idx = pageText.indexOf(text.slice(0, 40));
        if (idx >= 0) {
          const start = Math.max(0, idx - 320);
          const end = Math.min(pageText.length, idx + text.length + 320);
          surrounding = pageText.slice(start, end);
        } else {
          surrounding = pageText.slice(0, 800);
        }
      }
    } catch (_) {}

    notifyBridge('onTextSelected', JSON.stringify({
      selectedText: text,
      surroundingContext: surrounding,
      pageNumber: pageNum,
      leftRatio,
      topRatio,
      bottomRatio,
      rectsJson: '[]'
    }));
  }, 240);
});

container.addEventListener('touchstart', (e) => {
  if (e.touches.length === 1) {
    touchStartPoint = { x: e.touches[0].clientX, y: e.touches[0].clientY, t: Date.now() };
  } else {
    touchStartPoint = null;
  }
}, { passive: true });

container.addEventListener('touchend', (e) => {
  if (!touchStartPoint || e.changedTouches.length !== 1) return;
  const dx = Math.abs(e.changedTouches[0].clientX - touchStartPoint.x);
  const dy = Math.abs(e.changedTouches[0].clientY - touchStartPoint.y);
  const dt = Date.now() - touchStartPoint.t;
  touchStartPoint = null;

  if (dx < 12 && dy < 12 && dt < 280) {
    const sel = window.getSelection()?.toString()?.trim();
    if (sel) return;
    const now = Date.now();
    if (now - lastTapTime < 280) {
      lastTapTime = 0;
      window.MinabPdf.zoomBy(currentScale > 1.3 ? 1.0 / currentScale : 1.5);
    } else {
      lastTapTime = now;
      setTimeout(() => {
        if (lastTapTime !== 0 && Date.now() - lastTapTime >= 270) {
          lastTapTime = 0;
          notifyBridge('onViewerTapped');
        }
      }, 280);
    }
  }
}, { passive: true });

window.MinabPdf = {
  async load(url, initialPage = 1, initialZoom = 1.0, mode = 'VERTICAL', filter = 'NORMAL') {
    try {
      currentPage = Math.max(1, initialPage);
      currentScale = Math.max(0.5, initialZoom || 1.0);
      scrollMode = mode;
      this.setColorFilter(filter);

      bridgeLog('INFO', `pdfFetchStart: ${url}`);
      await ensureWorkerReady();
      const source = await createMainThreadPdfSource(url);

      const loadingTask = pdfjsLib.getDocument(source);
      pdfDoc = await loadingTask.promise;
      bridgeLog('INFO', `pdfParsed(${pdfDoc.numPages} pages)`);

      const meta = await pdfDoc.getMetadata().catch(() => ({}));
      const title = meta?.info?.Title || '';

      const firstPage = await pdfDoc.getPage(1);
      const vp = firstPage.getViewport({ scale: 1.0 });
      baseFitScale = getCssScaleForViewport(vp.width, vp.height);
      const placeholderW = Math.floor(vp.width * baseFitScale * currentScale);
      const placeholderH = Math.floor(vp.height * baseFitScale * currentScale);

      pagesWrapper.innerHTML = '';
      pageContainers.length = 0;
      renderedPages.clear();

      for (let i = 1; i <= pdfDoc.numPages; i++) {
        const div = document.createElement('div');
        div.className = 'pdf-page-container';
        div.dataset.pageNumber = String(i);
        div.style.width = `${placeholderW}px`;
        div.style.height = `${placeholderH}px`;
        pagesWrapper.appendChild(div);
        pageContainers.push(div);
      }

      updateScrollClasses();
      setupObserver();
      this.goToPage(currentPage);
      notifyBridge('onDocumentLoaded', pdfDoc.numPages, title);
      extractOutline();
    } catch (err) {
      const msg = err?.message || String(err) || 'Failed to load PDF';
      bridgeLog('ERROR', `load failed: ${msg}`);
      notifyBridge('onLoadError', msg);
    }
  },

  goToPage(pageNum) {
    if (!pdfDoc) return;
    const target = Math.min(Math.max(1, pageNum), pdfDoc.numPages);
    currentPage = target;
    applySinglePageVisibility();
    const div = pageContainers[target - 1];
    if (div) {
      div.scrollIntoView({ behavior: 'auto', block: 'start' });
    }
    renderPage(target);
    notifyBridge('onPageChanged', target, currentScale);
  },

  nextPage() {
    if (pdfDoc && currentPage < pdfDoc.numPages) {
      this.goToPage(currentPage + 1);
    }
  },

  previousPage() {
    if (pdfDoc && currentPage > 1) {
      this.goToPage(currentPage - 1);
    }
  },

  zoomBy(factor) {
    currentScale = Math.min(Math.max(currentScale * factor, 0.6), 3.5);
    rerenderVisible();
    notifyBridge('onPageChanged', currentPage, currentScale);
  },

  setZoomMode(mode) {
    zoomMode = mode;
    currentScale = 1.0;
    rerenderVisible();
  },

  rotateClockwise() {
    rotationDeg = (rotationDeg + 90) % 360;
    rerenderVisible();
  },

  setScrollMode(mode) {
    scrollMode = mode;
    updateScrollClasses();
    this.goToPage(currentPage);
  },

  onResize() {
    if (!pdfDoc) return;
    rerenderVisible();
  },

  setColorFilter(filter) {
    container.classList.remove('filter-normal', 'filter-smart-dark', 'filter-sepia', 'filter-high-contrast');
    switch (filter) {
      case 'SMART_DARK': container.classList.add('filter-smart-dark'); break;
      case 'SEPIA': container.classList.add('filter-sepia'); break;
      case 'HIGH_CONTRAST': container.classList.add('filter-high-contrast'); break;
      default: container.classList.add('filter-normal'); break;
    }
  },

  async search(query) {
    this.clearSearch();
    const q = (query || '').trim().toLowerCase();
    if (!pdfDoc || !q) {
      notifyBridge('onSearchResult', 0, 0);
      return;
    }
    for (let p = 1; p <= pdfDoc.numPages; p++) {
      const page = await pdfDoc.getPage(p);
      const tc = await page.getTextContent();
      const pageText = tc.items.map((it) => it.str).join(' ').toLowerCase();
      if (pageText.includes(q)) {
        searchMatches.push(p);
      }
    }
    if (searchMatches.length > 0) {
      activeMatchIndex = 0;
      await this.highlightCurrentSearchPage(q);
      notifyBridge('onSearchResult', 1, searchMatches.length);
    } else {
      notifyBridge('onSearchResult', 0, 0);
    }
  },

  async highlightCurrentSearchPage(q) {
    const pageNum = searchMatches[activeMatchIndex];
    this.goToPage(pageNum);
    await renderPage(pageNum);
    const tl = pageContainers[pageNum - 1]?.querySelector('.textLayer');
    if (tl && q) {
      tl.querySelectorAll('span').forEach((sp) => {
        if (sp.textContent.toLowerCase().includes(q)) {
          sp.classList.add('search-match-active');
        }
      });
    }
  },

  nextMatch() {
    if (searchMatches.length === 0) return;
    activeMatchIndex = (activeMatchIndex + 1) % searchMatches.length;
    this.goToPage(searchMatches[activeMatchIndex]);
    notifyBridge('onSearchResult', activeMatchIndex + 1, searchMatches.length);
  },

  prevMatch() {
    if (searchMatches.length === 0) return;
    activeMatchIndex = (activeMatchIndex - 1 + searchMatches.length) % searchMatches.length;
    this.goToPage(searchMatches[activeMatchIndex]);
    notifyBridge('onSearchResult', activeMatchIndex + 1, searchMatches.length);
  },

  clearSearch() {
    searchMatches = [];
    activeMatchIndex = -1;
    document.querySelectorAll('.search-match, .search-match-active').forEach((el) => {
      el.classList.remove('search-match', 'search-match-active');
    });
  },

  clearSelection() {
    window.getSelection()?.removeAllRanges();
  },

  applyHighlights(_highlights) {
    // Saved highlights are persisted in Room and accessible in Notes/Bookmarks drawer and Markdown export.
  }
};

bridgeLog('INFO', 'viewerReady');
notifyBridge('onViewerReady');
