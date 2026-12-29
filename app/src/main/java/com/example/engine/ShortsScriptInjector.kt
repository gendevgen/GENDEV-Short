package com.example.engine

import com.example.data.DataSaverMode

object ShortsScriptInjector {

    fun buildOptimizationScript(
        mode: DataSaverMode,
        hideClutter: Boolean,
        autoLoop: Boolean,
    ): String {
        val hideCss = if (hideClutter) {
            """
            ytm-pivot-bar-renderer,
            ytm-mobile-topbar-renderer,
            .mobile-topbar-header,
            ytm-promoted-sparkles-web-renderer,
            ytm-promoted-video-renderer,
            ytm-banner-promo-renderer,
            ytm-mealbar-promo-renderer,
            ytm-upsell-dialog-renderer,
            ytm-app-banner-renderer,
            tp-yt-paper-dialog[role="dialog"] ytm-upsell-dialog-renderer,
            .reel-player-header-renderer a[href="/"],
            a[href^="/feed"],
            a[href="/"] {
              display: none !important;
              visibility: hidden !important;
              height: 0 !important;
              max-height: 0 !important;
              pointer-events: none !important;
            }
            """.trimIndent()
        } else {
            ""
        }

        val extremeCss = if (mode == DataSaverMode.EXTREME) {
            """
            * {
              animation-duration: 0.01ms !important;
              transition-duration: 0.01ms !important;
            }
            ytm-reel-player-overlay-renderer .reel-player-avatar,
            img.yt-core-image[src*="yt3."] {
              opacity: 0.25 !important;
            }
            """.trimIndent()
        } else {
            ""
        }

        val isDataSaver = mode != DataSaverMode.NORMAL
        val preloadHint = if (isDataSaver) "metadata" else "auto"

        return """
        (function() {
          try {
            var styleId = 'gendev-short-style';
            var existing = document.getElementById(styleId);
            if (!existing) {
              existing = document.createElement('style');
              existing.id = styleId;
              document.head.appendChild(existing);
            }
            existing.textContent = `
              html, body {
                background-color: #0A0A0F !important;
                overscroll-behavior-y: contain !important;
              }
              $hideCss
              $extremeCss
            `;

            // Tune HTML5 video elements for fast startup and reduced buffer waste
            var videos = document.querySelectorAll('video');
            videos.forEach(function(v) {
              v.preload = '$preloadHint';
              v.loop = ${if (autoLoop) "true" else "false"};
              v.setAttribute('playsinline', '');
              v.setAttribute('webkit-playsinline', '');
            });
          } catch (e) {}
        })();
        """.trimIndent()
    }

    const val PAUSE_VIDEOS_SCRIPT = """
        (function() {
          try {
            document.querySelectorAll('video').forEach(function(v) {
              if (!v.paused) {
                v.dataset.gendevWasPlaying = '1';
                v.pause();
              }
            });
          } catch (e) {}
        })();
    """

    const val RESUME_VIDEOS_SCRIPT = """
        (function() {
          try {
            document.querySelectorAll('video').forEach(function(v) {
              if (v.dataset.gendevWasPlaying === '1') {
                v.dataset.gendevWasPlaying = '0';
                var p = v.play();
                if (p && p.catch) p.catch(function(){});
              }
            });
          } catch (e) {}
        })();
    """

    const val NEXT_SHORT_SCRIPT = """
        (function() {
          try {
            var btn = document.querySelector('[aria-label*="Next video"], [aria-label*="Berikutnya"], #navigation-button-down button');
            if (btn) { btn.click(); return; }
            var container = document.querySelector('ytm-shorts, #shorts-container, ytd-shorts') || window;
            container.scrollBy({ top: window.innerHeight, behavior: 'smooth' });
          } catch (e) {}
        })();
    """

    const val PREV_SHORT_SCRIPT = """
        (function() {
          try {
            var btn = document.querySelector('[aria-label*="Previous video"], [aria-label*="Sebelumnya"], #navigation-button-up button');
            if (btn) { btn.click(); return; }
            var container = document.querySelector('ytm-shorts, #shorts-container, ytd-shorts') || window;
            container.scrollBy({ top: -window.innerHeight, behavior: 'smooth' });
          } catch (e) {}
        })();
    """

    const val EXTRACT_TITLE_SCRIPT = """
        (function() {
          try {
            var h = document.querySelector('.reel-player-header-renderer .title, h2.slim-video-information-title, ytm-reel-player-header-renderer h2');
            if (h && h.innerText && h.innerText.trim().length > 0) return h.innerText.trim();
            return document.title.replace(/\s*-\s*YouTube\s*$/i, '').trim();
          } catch (e) { return ''; }
        })();
    """

    /**
     * Configures and runs the rolling batch preloader inside YouTube mobile WebView.
     * Prepares up to [batchSize] upcoming Shorts per batch using DOM video preload hints
     * and sequential low-priority prefetch requests to warm the HTTP cache without wasting RAM.
     */
    fun buildPreloaderScript(
        batchNumber: Int,
        batchSize: Int,
        enabled: Boolean,
        dataSaverMode: DataSaverMode,
    ): String {
        val safeBatchSize = batchSize.coerceIn(3, 15)
        val allowAutoVideoPreload = dataSaverMode != DataSaverMode.EXTREME
        val delayMs = when (dataSaverMode) {
            DataSaverMode.NORMAL -> 180
            DataSaverMode.BALANCED -> 350
            DataSaverMode.EXTREME -> 600
        }
        return """
        (function() {
          try {
            if (!window.__gendevPreloader) {
              window.__gendevPreloader = {
                batchNumber: $batchNumber,
                batchSize: $safeBatchSize,
                enabled: $enabled,
                preparedIds: {},
                discoveredIds: {},
                queue: [],
                isPreparing: false,
                abortCtrl: null,
                timerId: null,
                linkNodes: [],
                stop: function() {
                  this.enabled = false;
                  this.isPreparing = false;
                  this.queue = [];
                  if (this.timerId) { clearTimeout(this.timerId); this.timerId = null; }
                  if (this.abortCtrl) { try { this.abortCtrl.abort(); } catch (e) {} this.abortCtrl = null; }
                },
                clearBatchLinks: function() {
                  this.linkNodes.forEach(function(n) {
                    if (n && n.parentNode) n.parentNode.removeChild(n);
                  });
                  this.linkNodes = [];
                },
                startBatch: function(num, size, isEnabled) {
                  var changedBatch = (num !== this.batchNumber);
                  this.batchNumber = num;
                  this.batchSize = size;
                  this.enabled = isEnabled;
                  if (!isEnabled) {
                    this.stop();
                    return;
                  }
                  if (changedBatch) {
                    this.stop();
                    this.enabled = true;
                    this.clearBatchLinks();
                    this.preparedIds = {};
                    this.discoveredIds = {};
                    this.queue = [];
                  }
                  this.scanAndEnqueue();
                },
                extractId: function(href) {
                  if (!href) return null;
                  var m = href.match(/\/shorts\/([A-Za-z0-9_-]{6,20})/);
                  return m ? m[1] : null;
                },
                scanAndEnqueue: function() {
                  if (!this.enabled) return;
                  var self = this;
                  var currentId = this.extractId(location.pathname || '');
                  var preparedCount = Object.keys(this.preparedIds).length;

                  // 1. Pre-buffer already attached <video> elements inside the Shorts reel DOM
                  if ($allowAutoVideoPreload) {
                    var videos = document.querySelectorAll('video');
                    for (var i = 0; i < videos.length; i++) {
                      if (preparedCount >= this.batchSize) break;
                      var v = videos[i];
                      v.preload = 'auto';
                      v.setAttribute('playsinline', '');
                      if (v.dataset.gendevPreloadedBatch !== String(this.batchNumber)) {
                        v.dataset.gendevPreloadedBatch = String(this.batchNumber);
                        var vidKey = 'dom_' + i;
                        this.discoveredIds[vidKey] = true;
                        this.preparedIds[vidKey] = true;
                        preparedCount = Object.keys(this.preparedIds).length;
                        if (v.readyState < 2 && v.src) {
                          try { v.load(); } catch (e) {}
                        }
                      }
                    }
                  }

                  // 2. Discover upcoming /shorts/<id> URLs from DOM links
                  var links = document.querySelectorAll('a[href*="/shorts/"]');
                  for (var j = 0; j < links.length; j++) {
                    if (Object.keys(this.discoveredIds).length >= this.batchSize) break;
                    var rawHref = links[j].getAttribute('href') || '';
                    var sid = this.extractId(rawHref);
                    if (!sid || sid === currentId || this.discoveredIds[sid]) continue;
                    this.discoveredIds[sid] = true;
                    this.queue.push('https://m.youtube.com/shorts/' + sid);
                  }

                  this.processNext();
                },
                processNext: function() {
                  if (!this.enabled) { this.isPreparing = false; return; }
                  if (Object.keys(this.preparedIds).length >= this.batchSize) {
                    this.isPreparing = false;
                    this.queue = [];
                    return;
                  }
                  if (this.isPreparing || this.queue.length === 0) return;

                  var self = this;
                  var nextUrl = this.queue.shift();
                  var sid = this.extractId(nextUrl);
                  if (!sid || this.preparedIds[sid]) {
                    this.processNext();
                    return;
                  }

                  this.isPreparing = true;

                  // Add browser prefetch hint
                  try {
                    var link = document.createElement('link');
                    link.rel = 'prefetch';
                    link.as = 'document';
                    link.href = nextUrl;
                    document.head.appendChild(link);
                    this.linkNodes.push(link);
                  } catch (e) {}

                  // Warm HTTP cache sequentially with low priority
                  try {
                    this.abortCtrl = typeof AbortController !== 'undefined' ? new AbortController() : null;
                    var opts = { credentials: 'include', priority: 'low' };
                    if (this.abortCtrl) opts.signal = this.abortCtrl.signal;
                    fetch(nextUrl, opts)
                      .then(function() {
                        self.preparedIds[sid] = true;
                      })
                      .catch(function() {
                        // Still mark hint attempted so queue doesn't stall on blocked/offline URL
                        self.preparedIds[sid] = true;
                      })
                      .finally(function() {
                        self.isPreparing = false;
                        self.abortCtrl = null;
                        if (self.enabled && self.queue.length > 0 && Object.keys(self.preparedIds).length < self.batchSize) {
                          self.timerId = setTimeout(function() { self.processNext(); }, $delayMs);
                        }
                      });
                  } catch (e) {
                    self.preparedIds[sid] = true;
                    self.isPreparing = false;
                  }
                },
                status: function() {
                  return JSON.stringify({
                    batchNumber: this.batchNumber,
                    batchSize: this.batchSize,
                    prepared: Math.min(Object.keys(this.preparedIds).length, this.batchSize),
                    discovered: Math.min(Object.keys(this.discoveredIds).length, this.batchSize),
                    isPreparing: this.isPreparing || this.queue.length > 0
                  });
                }
              };
            }
            window.__gendevPreloader.startBatch($batchNumber, $safeBatchSize, $enabled);
          } catch (e) {}
        })();
        """.trimIndent()
    }

    const val GET_PRELOAD_STATUS_SCRIPT = """
        (function() {
          try {
            if (!window.__gendevPreloader) return '';
            window.__gendevPreloader.scanAndEnqueue();
            return window.__gendevPreloader.status();
          } catch (e) { return ''; }
        })();
    """

    const val STOP_PRELOADER_SCRIPT = """
        (function() {
          try {
            if (window.__gendevPreloader) window.__gendevPreloader.stop();
          } catch (e) {}
        })();
    """
}
