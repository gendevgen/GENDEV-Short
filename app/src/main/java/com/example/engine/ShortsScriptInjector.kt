package com.example.engine

import com.example.data.DataSaverMode

object ShortsScriptInjector {

    fun buildOptimizationScript(
        mode: DataSaverMode,
        hideClutter: Boolean,
        autoLoop: Boolean,
        cleanScreen: Boolean = false,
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
            ytm-app-banner-renderer {
              display: none !important;
              height: 0 !important;
              min-height: 0 !important;
              pointer-events: none !important;
            }
            """.trimIndent()
        } else {
            ""
        }

        val extremeCss = if (mode == DataSaverMode.EXTREME) {
            """
            ytm-reel-player-overlay-renderer .reel-player-avatar,
            img.yt-core-image[src*="yt3."] {
              opacity: 0.35 !important;
            }
            """.trimIndent()
        } else {
            ""
        }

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
                margin: 0 !important;
                padding: 0 !important;
                background-color: #000000 !important;
                overscroll-behavior-y: contain !important;
              }
              #app, ytm-app, ytm-browse, ytm-shorts, #shorts-container,
              .reel-video-in-sequence, ytm-reel-video-renderer,
              .player-container, #player-container-id,
              .html5-video-player, .html5-video-container {
                background-color: #000000 !important;
                margin-top: 0 !important;
                padding-top: 0 !important;
              }
              ytm-reel-video-renderer, .reel-video-in-sequence {
                min-height: 100dvh !important;
                height: 100dvh !important;
                width: 100vw !important;
              }
              .player-container, #player-container-id,
              .html5-video-player, .html5-video-container {
                width: 100% !important;
                height: 100% !important;
                max-width: none !important;
                max-height: none !important;
              }
              video, video.html5-main-video {
                width: 100% !important;
                height: 100% !important;
                max-width: none !important;
                max-height: none !important;
                object-fit: cover !important;
                background-color: #000000 !important;
              }
              /* Clean Screen mode hides YouTube mobile overlays without breaking scroll */
              html.gendev-clean-screen ytm-reel-player-overlay-renderer,
              html.gendev-clean-screen reel-player-overlay-renderer,
              html.gendev-clean-screen .reel-player-overlay-actions,
              html.gendev-clean-screen .reel-player-header-renderer,
              html.gendev-clean-screen ytm-reel-player-header-renderer,
              html.gendev-clean-screen .reel-action-bar,
              html.gendev-clean-screen .reel-player-overlay-main-content,
              html.gendev-clean-screen ytm-shorts-player-controls,
              html.gendev-clean-screen ytm-reel-player-overlay-renderer button,
              html.gendev-clean-screen ytm-mobile-topbar-renderer,
              html.gendev-clean-screen .mobile-topbar-header,
              html.gendev-clean-screen ytm-pivot-bar-renderer,
              html.gendev-clean-screen .ytp-chrome-top,
              html.gendev-clean-screen .ytp-chrome-bottom,
              html.gendev-clean-screen .ytm-shorts-lockup-view-model-v2 {
                opacity: 0 !important;
                pointer-events: none !important;
                transition: opacity 0.2s ease !important;
              }
              $hideCss
              $extremeCss
            `;

            document.documentElement.classList.toggle('gendev-clean-screen', ${if (cleanScreen) "true" else "false"});

            // Keep active video fast-starting with preload='auto'
            var videos = document.querySelectorAll('video');
            videos.forEach(function(v) {
              v.preload = 'auto';
              v.loop = ${if (autoLoop) "true" else "false"};
              v.setAttribute('playsinline', '');
              v.setAttribute('webkit-playsinline', '');
              v.style.objectFit = 'cover';
            });
          } catch (e) {}
        })();
        """.trimIndent()
    }

    /** Instant toggle for Clean Screen overlay hiding without reloading the video. */
    fun buildCleanScreenScript(enabled: Boolean): String = """
        (function() {
          try {
            document.documentElement.classList.toggle('gendev-clean-screen', ${if (enabled) "true" else "false"});
          } catch (e) {}
        })();
    """.trimIndent()

    /** Finds the currently visible Short video inside the viewport. */
    private const val ACTIVE_VIDEO_JS = """
        function __findActiveVideo() {
          var videos = document.querySelectorAll('video');
          var vh = window.innerHeight || 800;
          var best = null;
          var bestScore = -1;
          for (var i = 0; i < videos.length; i++) {
            var v = videos[i];
            var r = v.getBoundingClientRect();
            if (r.height < 60 || r.width < 60) continue;
            var visible = Math.min(r.bottom, vh) - Math.max(r.top, 0);
            if (visible > bestScore) {
              bestScore = visible;
              best = v;
            }
          }
          return best || videos[0] || null;
        }
    """

    const val TOGGLE_PLAY_PAUSE_SCRIPT = """
        (function() {
          try {
            $ACTIVE_VIDEO_JS
            var v = __findActiveVideo();
            if (!v) return 'unknown';
            if (v.paused) {
              var p = v.play();
              if (p && p.catch) p.catch(function(){});
              return 'playing';
            } else {
              v.pause();
              return 'paused';
            }
          } catch (e) { return 'unknown'; }
        })();
    """

    const val QUERY_PLAYBACK_STATE_SCRIPT = """
        (function() {
          try {
            $ACTIVE_VIDEO_JS
            var v = __findActiveVideo();
            if (!v) return 'unknown';
            return v.paused ? 'paused' : 'playing';
          } catch (e) { return 'unknown'; }
        })();
    """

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
            $ACTIVE_VIDEO_JS
            var v = __findActiveVideo();
            if (v) {
              var p = v.play();
              if (p && p.catch) p.catch(function(){});
            }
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
     * Gentle rolling batch preloader that ONLY starts after the active Short is ready
     * so it NEVER slows down current video startup.
     */
    fun buildPreloaderScript(
        batchNumber: Int,
        batchSize: Int,
        enabled: Boolean,
        dataSaverMode: DataSaverMode,
    ): String {
        val safeBatchSize = batchSize.coerceIn(3, 15)
        val delayMs = when (dataSaverMode) {
            DataSaverMode.NORMAL -> 600
            DataSaverMode.BALANCED -> 900
            DataSaverMode.EXTREME -> 1400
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
                timerId: null,
                linkNodes: [],
                stop: function() {
                  this.enabled = false;
                  this.isPreparing = false;
                  this.queue = [];
                  if (this.timerId) { clearTimeout(this.timerId); this.timerId = null; }
                },
                clearBatchLinks: function() {
                  this.linkNodes.forEach(function(n) {
                    if (n && n.parentNode) n.parentNode.removeChild(n);
                  });
                  this.linkNodes = [];
                },
                activeVideoReady: function() {
                  var vs = document.querySelectorAll('video');
                  for (var i = 0; i < vs.length; i++) {
                    if (vs[i].readyState >= 2) return true;
                  }
                  return false;
                },
                startBatch: function(num, size, isEnabled) {
                  var changedBatch = (num !== this.batchNumber);
                  this.batchNumber = num;
                  this.batchSize = size;
                  this.enabled = isEnabled;
                  if (!isEnabled) { this.stop(); return; }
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
                  // Wait until active video is ready so we never compete for bandwidth
                  if (!this.activeVideoReady()) return;

                  var currentId = this.extractId(location.pathname || '');
                  var videos = document.querySelectorAll('video');
                  for (var i = 0; i < videos.length; i++) {
                    if (Object.keys(this.preparedIds).length >= this.batchSize) break;
                    var v = videos[i];
                    v.preload = 'auto';
                    if (v.dataset.gendevPreloadedBatch !== String(this.batchNumber)) {
                      v.dataset.gendevPreloadedBatch = String(this.batchNumber);
                      var key = 'dom_' + i;
                      this.discoveredIds[key] = true;
                      this.preparedIds[key] = true;
                    }
                  }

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
                  if (!this.enabled || this.isPreparing || this.queue.length === 0) return;
                  if (Object.keys(this.preparedIds).length >= this.batchSize) {
                    this.isPreparing = false;
                    this.queue = [];
                    return;
                  }
                  var self = this;
                  var nextUrl = this.queue.shift();
                  var sid = this.extractId(nextUrl);
                  if (!sid || this.preparedIds[sid]) { this.processNext(); return; }

                  this.isPreparing = true;
                  try {
                    var link = document.createElement('link');
                    link.rel = 'prefetch';
                    link.as = 'document';
                    link.href = nextUrl;
                    document.head.appendChild(link);
                    this.linkNodes.push(link);
                  } catch (e) {}

                  this.preparedIds[sid] = true;
                  this.timerId = setTimeout(function() {
                    self.isPreparing = false;
                    self.processNext();
                  }, $delayMs);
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
