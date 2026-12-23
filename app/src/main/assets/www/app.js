(function () {
  'use strict';

  var ctrlArmed = false;

  var term = new Terminal({
    cursorBlink: true,
    cursorStyle: 'block',
    fontFamily: "'DejaVu Sans Mono', 'Droid Sans Mono', monospace",
    fontSize: 14,
    scrollback: 8000,
    theme: {
      background: '#0B0F14',
      foreground: '#E6EDF3',
      cursor: '#3FB950',
      cursorAccent: '#0B0F14',
      selectionBackground: '#264F78',
      black: '#0B0F14', red: '#FF7B72', green: '#3FB950', yellow: '#D29922',
      blue: '#58A6FF', magenta: '#BC8CFF', cyan: '#39C5CF', white: '#C9D1D9',
      brightBlack: '#6E7681', brightRed: '#FFA198', brightGreen: '#56D364',
      brightYellow: '#E3B341', brightBlue: '#79C0FF', brightMagenta: '#D2A8FF',
      brightCyan: '#56D4DD', brightWhite: '#F0F6FC'
    }
  });

  var fitAddon = new FitAddon.FitAddon();
  term.loadAddon(fitAddon);
  term.open(document.getElementById('terminal'));

  function doFit() {
    try { fitAddon.fit(); } catch (e) {}
  }
  function rafFit() {
    requestAnimationFrame(function () { doFit(); });
  }

  function updateCtrl() {
    var btn = document.getElementById('k-ctrl');
    if (btn) btn.classList.toggle('armed', ctrlArmed);
  }

  term.onData(function (data) {
    if (ctrlArmed && data.length === 1) {
      ctrlArmed = false;
      updateCtrl();
      var code = data.toUpperCase().charCodeAt(0);
      if (code >= 64 && code <= 95) data = String.fromCharCode(code - 64);
    }
    try { TuxTerm.send(data); } catch (e) {}
  });

  term.onResize(function (size) {
    try { TuxTerm.resize(size.cols, size.rows); } catch (e) {}
  });

  window.tuxWrite = function (text) { term.write(text); };

  function raw(s) {
    try { TuxTerm.send(s); } catch (e) {}
  }

  document.getElementById('keys').addEventListener('click', function (ev) {
    var btn = ev.target.closest('button');
    if (!btn) return;
    var k = btn.getAttribute('data-k');
    switch (k) {
      case 'esc': raw('\x1b'); break;
      case 'tab': raw('\t'); break;
      case 'ctrl': ctrlArmed = !ctrlArmed; updateCtrl(); break;
      case 'ctrlc': ctrlArmed = false; updateCtrl(); raw('\x03'); break;
      case 'up': raw('\x1b[A'); break;
      case 'down': raw('\x1b[B'); break;
      case 'right': raw('\x1b[C'); break;
      case 'left': raw('\x1b[D'); break;
      case 'pipe': raw('|'); break;
      case 'dash': raw('-'); break;
      case 'slash': raw('/'); break;
      case 'tilde': raw('~'); break;
      case 'paste': try { TuxTerm.pasteFromClipboard(); } catch (e) {} break;
      case 'kb': term.focus(); break;
    }
  });

  // Tapping the terminal focuses xterm's hidden textarea and opens the keyboard.
  document.getElementById('terminal').addEventListener('touchstart', function () {
    setTimeout(function () { term.focus(); }, 0);
  }, { passive: true });

  window.addEventListener('resize', rafFit);
  window.addEventListener('orientationchange', function () { setTimeout(rafFit, 200); });
  if (window.visualViewport) {
    window.visualViewport.addEventListener('resize', rafFit);
  }
  setTimeout(rafFit, 60);
  setTimeout(rafFit, 300);
  setTimeout(function () { doFit(); term.focus(); }, 600);
})();
