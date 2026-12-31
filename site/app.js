/**
 * QuizLive 2.9 Landing Page — Progressive Enhancement JS
 * Mobile menu, install tabs, copy buttons, year update
 * No external dependencies, works without JS (graceful degradation)
 */
(function () {
  'use strict';

  // ---- Year update in greeting ----
  function updateYear() {
    var yearEl = document.querySelector('.hero-greeting');
    if (yearEl) {
      var currentYear = new Date().getFullYear();
      // Next year for "Happy New Year" greeting
      var nextYear = currentYear + 1;
      yearEl.textContent = 'С Новым ' + nextYear + ' Годом!';
    }
  }

  // ---- Mobile Navigation ----
  function initMobileNav() {
    var toggle = document.getElementById('navToggle');
    var navList = document.getElementById('navList');
    if (!toggle || !navList) return;

    var nav = navList.closest('.nav');
    var isOpen = false;

    function setOpen(open) {
      isOpen = open;
      toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
      toggle.setAttribute('aria-label', open ? 'Закрыть меню' : 'Открыть меню');
      navList.classList.toggle('open', open);
      if (nav) nav.classList.toggle('open', open);
      document.body.style.overflow = open ? 'hidden' : '';
    }

    toggle.addEventListener('click', function () { setOpen(!isOpen); });

    // Close on link click
    navList.querySelectorAll('.nav-link').forEach(function (link) {
      link.addEventListener('click', function () { if (isOpen) setOpen(false); });
    });

    // Close on Escape
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && isOpen) setOpen(false);
    });

    // Close on outside click
    document.addEventListener('click', function (e) {
      if (isOpen && !toggle.contains(e.target) && !navList.contains(e.target)) setOpen(false);
    });
  }

  // ---- Install Tabs ----
  function initInstallTabs() {
    var tabs = document.querySelectorAll('.install-tab');
    var panels = document.querySelectorAll('.install-panel');
    if (!tabs.length || !panels.length) return;

    function activateTab(targetId) {
      tabs.forEach(function (tab) {
        var isActive = tab.getAttribute('aria-controls') === targetId;
        tab.classList.toggle('active', isActive);
        tab.setAttribute('aria-selected', isActive ? 'true' : 'false');
        tab.setAttribute('tabindex', isActive ? '0' : '-1');
      });
      panels.forEach(function (panel) {
        var isActive = panel.id === targetId;
        panel.classList.toggle('active', isActive);
        panel.hidden = !isActive;
        panel.setAttribute('tabindex', isActive ? '0' : '-1');
      });
    }

    // Синхронизируем начальное состояние с разметкой (JS-версия показывает один способ).
    var initialTab = document.querySelector('.install-tab.active') || tabs[0];
    activateTab(initialTab.getAttribute('aria-controls'));

    tabs.forEach(function (tab) {
      tab.addEventListener('click', function () {
        var target = tab.getAttribute('aria-controls');
        if (target) activateTab(target);
      });
      tab.addEventListener('keydown', function (e) {
        var index = Array.from(tabs).indexOf(tab);
        var nextIndex = index;
        if (e.key === 'ArrowRight' || e.key === 'ArrowDown') {
          nextIndex = (index + 1) % tabs.length;
          e.preventDefault();
        } else if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') {
          nextIndex = (index - 1 + tabs.length) % tabs.length;
          e.preventDefault();
        } else if (e.key === 'Home') {
          nextIndex = 0;
          e.preventDefault();
        } else if (e.key === 'End') {
          nextIndex = tabs.length - 1;
          e.preventDefault();
        }
        if (nextIndex !== index) {
          tabs[nextIndex].focus();
          activateTab(tabs[nextIndex].getAttribute('aria-controls'));
        }
      });
    });
  }

  // ---- Copy to Clipboard ----
  function initCopyButtons() {
    var copyButtons = document.querySelectorAll('.copy-btn');
    if (!copyButtons.length) return;

    // Check for Clipboard API support
    var hasClipboardAPI = navigator.clipboard && window.isSecureContext;

    copyButtons.forEach(function (btn) {
      var codeBlock = btn.closest('.code-block');
      var code = btn.getAttribute('data-copy');
      if (!code) return;

      btn.addEventListener('click', function () {
        function doCopy(text) {
          if (hasClipboardAPI) {
            return navigator.clipboard.writeText(text);
          } else {
            // Fallback for non-secure contexts
            var textarea = document.createElement('textarea');
            textarea.value = text;
            textarea.style.position = 'fixed';
            textarea.style.opacity = '0';
            document.body.appendChild(textarea);
            textarea.select();
            try {
              document.execCommand('copy');
              return Promise.resolve();
            } catch (err) {
              return Promise.reject(err);
            } finally {
              document.body.removeChild(textarea);
            }
          }
        }

        doCopy(code).then(function () {
          btn.classList.add('copied');
          var originalText = btn.innerHTML;
          btn.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" style="width:14px;height:14px"><polyline points="20 6 9 17 4 12"/></svg><span>Скопировано</span>';
          btn.style.color = '#70edcc';
          btn.style.borderColor = '#70edcc';
          setTimeout(function () {
            btn.classList.remove('copied');
            btn.innerHTML = originalText;
            btn.style.color = '';
            btn.style.borderColor = '';
          }, 2000);
        }).catch(function () {
          // Fallback: select text for manual copy
          if (codeBlock) {
            var codeEl = codeBlock.querySelector('code');
            if (codeEl) {
              var range = document.createRange();
              range.selectNodeContents(codeEl);
              var selection = window.getSelection();
              selection.removeAllRanges();
              selection.addRange(range);
            }
          }
        });
      });

      // Keyboard support
      btn.addEventListener('keydown', function (e) {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          btn.click();
        }
      });
    });
  }

  // ---- Smooth scroll for anchor links ----
  function initSmoothScroll() {
    document.querySelectorAll('a[href^="#"]').forEach(function (anchor) {
      anchor.addEventListener('click', function (e) {
        var targetId = this.getAttribute('href').slice(1);
        if (!targetId) return;
        var target = document.getElementById(targetId);
        if (target) {
          e.preventDefault();
          var headerOffset = 80;
          var elementPosition = target.getBoundingClientRect().top;
          var offsetPosition = elementPosition + window.pageYOffset - headerOffset;
          window.scrollTo({ top: offsetPosition, behavior: 'smooth' });
          target.focus({ preventScroll: true });
        }
      });
    });
  }

  // ---- Initialize all ----
  function init() {
    updateYear();
    initMobileNav();
    initInstallTabs();
    initCopyButtons();
    initSmoothScroll();
  }

  // Run on DOM ready
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
