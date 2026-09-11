/* RarPanel 1.0.0 — client-side theme options (stored per browser) */
(function () {
  'use strict';

  var DEFAULTS = { accent: '#ff8c42', anim: true, compact: false, bgBright: 100, fontScale: 100 };

  function load() {
    try { return Object.assign({}, DEFAULTS, JSON.parse(localStorage.getItem('rarpanel') || '{}')); }
    catch (e) { return Object.assign({}, DEFAULTS); }
  }
  function save(s) { try { localStorage.setItem('rarpanel', JSON.stringify(s)); } catch (e) {} }

  function apply(s) {
    var root = document.documentElement;
    root.style.setProperty('--rar-accent', s.accent);
    root.style.setProperty('--rar-bg-bright', (s.bgBright || 100) / 100);
    root.style.setProperty('--rar-font-scale', (s.fontScale || 100) / 100);
    root.classList.toggle('rar-anim', !!s.anim);
    root.classList.toggle('rar-compact', !!s.compact);
  }

  function isAuthPage() {
    return location.pathname.indexOf('/auth') === 0;
  }

  /* RarSMP favicon */
  function setFavicon() {
    document.querySelectorAll('link[rel*="icon"]').forEach(function (l) { l.remove(); });
    var link = document.createElement('link');
    link.rel = 'icon';
    link.type = 'image/png';
    link.href = '/extensions/rarpanel/favicon.png';
    document.head.appendChild(link);
  }

  function buildWidget(s) {
    if (document.getElementById('rar-settings-btn') || isAuthPage()) return;

    var btn = document.createElement('button');
    btn.id = 'rar-settings-btn';
    btn.type = 'button';
    btn.title = 'RarPanel options';
    btn.innerHTML = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"></circle><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h0a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51h0a1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v0a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"></path></svg>';

    var panel = document.createElement('div');
    panel.id = 'rar-settings-panel';
    panel.innerHTML =
      '<h4>RarPanel</h4>' +
      '<label>Accent color <input type="color" id="rar-opt-accent"></label>' +
      '<label>Animations <input type="checkbox" id="rar-opt-anim"></label>' +
      '<label>Compact mode <input type="checkbox" id="rar-opt-compact"></label>' +
      '<label>Background <input type="range" id="rar-opt-bg" min="40" max="130" step="5" style="width:110px;accent-color:var(--rar-accent)"></label>' +
      '<label>Text size <input type="range" id="rar-opt-font" min="85" max="115" step="5" style="width:110px;accent-color:var(--rar-accent)"></label>' +
      '<button class="rar-reset" id="rar-opt-reset" type="button">Reset to defaults</button>';

    document.body.appendChild(btn);
    document.body.appendChild(panel);

    var accent = panel.querySelector('#rar-opt-accent');
    var anim = panel.querySelector('#rar-opt-anim');
    var compact = panel.querySelector('#rar-opt-compact');
    var bg = panel.querySelector('#rar-opt-bg');
    var font = panel.querySelector('#rar-opt-font');
    accent.value = s.accent;
    anim.checked = !!s.anim;
    compact.checked = !!s.compact;
    bg.value = s.bgBright || 100;
    font.value = s.fontScale || 100;

    btn.addEventListener('click', function () { panel.classList.toggle('open'); });
    document.addEventListener('click', function (e) {
      if (!panel.contains(e.target) && e.target !== btn && !btn.contains(e.target)) {
        panel.classList.remove('open');
      }
    });

    function update() {
      s.accent = accent.value;
      s.anim = anim.checked;
      s.compact = compact.checked;
      s.bgBright = parseInt(bg.value, 10) || 100;
      s.fontScale = parseInt(font.value, 10) || 100;
      save(s); apply(s);
    }
    accent.addEventListener('input', update);
    anim.addEventListener('change', update);
    compact.addEventListener('change', update);
    bg.addEventListener('input', update);
    font.addEventListener('input', update);
    panel.querySelector('#rar-opt-reset').addEventListener('click', function () {
      s = Object.assign({}, DEFAULTS);
      accent.value = s.accent; anim.checked = s.anim; compact.checked = s.compact;
      bg.value = s.bgBright; font.value = s.fontScale;
      save(s); apply(s);
    });
  }

  var settings = load();
  apply(settings);
  setFavicon();

  function boot() { buildWidget(settings); }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', boot);
  } else {
    boot();
  }

  /* keep favicon + widget across SPA navigation */
  var lastPath = location.pathname;
  setInterval(function () {
    if (location.pathname !== lastPath) {
      lastPath = location.pathname;
      if (!isAuthPage()) buildWidget(settings);
    }
  }, 800);
})();
