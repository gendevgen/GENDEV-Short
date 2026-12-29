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
}
