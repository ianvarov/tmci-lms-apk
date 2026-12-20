(function () {
  var labelMap = [
    ['Bosh sahifa', 'Asosiy'],
    ['Dars jadvali', 'Jadval'],
    ['Mening fanlarim', 'Fanlar'],
    ['Mening baholarim', 'Baholar'],
    ['Baholarim', 'Baholar'],
    ['Fanlarim', 'Fanlar']
  ];

  function scanScheduleAndNotify() {
    if (window.__tmciScheduled || !window.TMCIApp || !location.pathname.includes('dashboard')) return;
    window.__tmciScheduled = true;
    var rows = document.querySelectorAll('a,li,div');
    var found = {};
    for (var i = 0; i < rows.length; i++) {
      var txt = (rows[i].innerText || '').replace(/\s+/g, ' ').trim();
      if (txt.length > 8 && txt.length < 80) {
        var m = /^(\d{1,2}:\d{2})(?:-\d{1,2}:\d{2})?\s+(.{3,40})/.exec(txt);
        if (m && !found[m[1]]) {
          found[m[1]] = true;
          window.TMCIApp.scheduleClass(m[1], m[2]);
        }
      }
    }
  }

  function polishUI() {
    document.querySelectorAll('canvas').forEach(function (c) {
      var cs = window.getComputedStyle(c);
      var r = c.getBoundingClientRect();
      if (cs.pointerEvents === 'none' && r.width > window.innerWidth * 0.7 && r.height > window.innerHeight * 0.5) {
        c.classList.add('tmci-snow-hidden');
      }
    });

    document.querySelectorAll('nav, [role="navigation"], .fixed.bottom-0').forEach(function (el) {
      var r = el.getBoundingClientRect();
      if (r.height > 30 && r.height < 120 && r.bottom >= window.innerHeight - 40) {
        el.classList.add('tmci-floating-dock');
      }
    });

    var nodes = document.querySelectorAll('a,button,span,p,div');
    for (var i = 0; i < nodes.length; i++) {
      var n = nodes[i];
      if (n.children.length > 0) continue;
      var t = (n.textContent || '').trim();
      if (!t) continue;
      for (var j = 0; j < labelMap.length; j++) {
        if (t === labelMap[j][0]) {
          n.textContent = labelMap[j][1];
          break;
        }
      }
    }

    scanScheduleAndNotify();
  }

  if (!window.__tmciHapticBound) {
    window.__tmciHapticBound = true;
    document.addEventListener('click', function (e) {
      if (e.target && e.target.closest && e.target.closest('a,button')) {
        if (window.TMCIApp) window.TMCIApp.haptic();
      }
    }, true);
  }

  polishUI();

  if (!window.__tmciObserver) {
    window.__tmciObserver = new MutationObserver(function () {
      clearTimeout(window.__tmciPolishTimer);
      window.__tmciPolishTimer = setTimeout(polishUI, 140);
    });
    if (document.body) {
      window.__tmciObserver.observe(document.body, { childList: true, subtree: true });
    }
  }
})();