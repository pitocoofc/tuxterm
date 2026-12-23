(function () {
  'use strict';

  var state = { info: null, distro: null, path: '/root' };
  var $ = function (id) { return document.getElementById(id); };

  function fmtSize(bytes) {
    if (!bytes) return '0 B';
    if (bytes < 1024) return bytes + ' B';
    if (bytes < 1048576) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / 1048576).toFixed(1) + ' MB';
  }

  function joinPath(base, name) {
    if (base === '/') return '/' + name;
    return base + '/' + name;
  }

  function parentOf(path) {
    if (!path || path === '/') return '/';
    var i = path.lastIndexOf('/');
    if (i <= 0) return '/';
    return path.substring(0, i);
  }

  async function api(url, options) {
    var r = await fetch(url, options);
    return r.json();
  }

  function query(params) {
    return Object.keys(params).map(function (k) {
      return encodeURIComponent(k) + '=' + encodeURIComponent(params[k]);
    }).join('&');
  }

  async function loadInfo() {
    var info = await api('/api/info');
    state.info = info;
    var sel = $('distro');
    sel.innerHTML = '';
    var list = info.distros || [];
    list.forEach(function (d) {
      var o = document.createElement('option');
      o.value = d.id;
      o.textContent = d.name + ' (~' + d.sizeMb + ' MB)';
      sel.appendChild(o);
    });
    if (info.active) {
      state.distro = info.active;
      sel.value = info.active;
    } else {
      state.distro = null;
    }
    sel.disabled = !info.active;
    $('warning').style.display = info.active ? 'none' : 'block';
    renderSystem();
    return info;
  }

  function renderSystem() {
    var info = state.info || {};
    var dl = $('sys-list');
    dl.innerHTML = '';
    var rows = [
      ['Sistema ativo', info.activeName || 'nenhum'],
      ['Porta', String(info.port || 8080)],
      ['Endereço', info.url || 'http://localhost:8080'],
      ['Root no Android', info.androidRoot ? 'su/Magisk detectado' : 'não detectado (sem root)'],
      ['Root na distro', info.guestRoot ? 'sim (uid 0 via proot)' : 'sem distro ativa'],
      ['Sistemas leves instalados', String((info.distros || []).length)]
    ];
    rows.forEach(function (r) {
      var dt = document.createElement('dt');
      dt.textContent = r[0];
      var dd = document.createElement('dd');
      dd.textContent = r[1];
      dl.appendChild(dt);
      dl.appendChild(dd);
    });
  }

  function addOutput(text) {
    var out = $('term-out');
    out.textContent += text;
    out.scrollTop = out.scrollHeight;
  }

  async function runCmd(cmd) {
    var clean = cmd.trim();
    if (!clean) return;
    if (!state.distro) {
      addOutput('\nNenhum sistema leve instalado.\n');
      return;
    }
    addOutput('\n$ ' + clean + '\n');
    try {
      var r = await api('/api/exec?' + query({ distro: state.distro }), {
        method: 'POST',
        headers: { 'Content-Type': 'text/plain' },
        body: clean
      });
      if (r.error) {
        addOutput(r.error + '\n');
        return;
      }
      var out = r.output || '';
      addOutput(out);
      if (out && !/\n$/.test(out)) addOutput('\n');
      addOutput('[código ' + r.code + ']\n');
    } catch (e) {
      addOutput('Erro de conexão: ' + e + '\n');
    }
  }

  async function loadFiles(path) {
    if (!state.distro) {
      $('file-list').innerHTML = '';
      $('files-path').textContent = 'Nenhum sistema leve instalado';
      return;
    }
    $('file-view').style.display = 'none';
    $('file-list').style.display = 'flex';
    var r = await api('/api/files?' + query({ distro: state.distro, path: path }));
    if (r.error) {
      $('files-path').textContent = r.error;
      $('file-list').innerHTML = '';
      return;
    }
    state.path = r.path;
    $('files-path').textContent = r.path;
    var list = $('file-list');
    list.innerHTML = '';
    if (r.path !== '/') {
      addRow('..', true, 0, parentOf(r.path));
    }
    (r.entries || []).forEach(function (e) {
      addRow(e.name, e.dir, e.size, joinPath(r.path, e.name));
    });
    if (!(r.entries || []).length && r.path === '/') {
      var empty = document.createElement('div');
      empty.className = 'file-row';
      empty.textContent = 'Pasta vazia';
      list.appendChild(empty);
    }
  }

  function addRow(name, isDir, size, path) {
    var btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'file-row' + (isDir ? ' dir' : '');
    var n = document.createElement('span');
    n.className = 'name';
    n.textContent = name;
    var m = document.createElement('span');
    m.className = 'meta';
    m.textContent = isDir ? 'pasta' : fmtSize(size);
    btn.appendChild(n);
    btn.appendChild(m);
    btn.addEventListener('click', function () {
      if (isDir) loadFiles(path); else viewFile(path);
    });
    $('file-list').appendChild(btn);
  }

  async function viewFile(path) {
    var r = await api('/api/file?' + query({ distro: state.distro, path: path }));
    $('file-list').style.display = 'none';
    $('file-view').style.display = 'block';
    $('file-name').textContent = path;
    $('file-content').textContent = r.error ? r.error : (r.content || '');
  }

  function bindTabs() {
    var buttons = document.querySelectorAll('.tabs button');
    buttons.forEach(function (b) {
      b.addEventListener('click', function () {
        buttons.forEach(function (x) { x.classList.remove('active'); });
        b.classList.add('active');
        document.querySelectorAll('.tab').forEach(function (t) { t.classList.remove('active'); });
        $('tab-' + b.getAttribute('data-tab')).classList.add('active');
        if (b.getAttribute('data-tab') === 'files') loadFiles(state.path);
        if (b.getAttribute('data-tab') === 'system') loadInfo();
      });
    });
  }

  document.addEventListener('DOMContentLoaded', async function () {
    bindTabs();

    $('term-form').addEventListener('submit', function (ev) {
      ev.preventDefault();
      var input = $('term-input');
      var cmd = input.value;
      input.value = '';
      runCmd(cmd);
    });

    document.querySelectorAll('.quick button[data-cmd]').forEach(function (b) {
      b.addEventListener('click', function () {
        var cmd = b.getAttribute('data-cmd');
        $('term-input').value = cmd;
        runCmd(cmd);
      });
    });

    $('clear-term').addEventListener('click', function () {
      $('term-out').textContent = '';
    });

    $('distro').addEventListener('change', async function () {
      var id = $('distro').value;
      await api('/api/select', { method: 'POST', body: id });
      state.path = '/root';
      await loadInfo();
    });

    $('files-up').addEventListener('click', function () {
      loadFiles(parentOf(state.path));
    });

    $('file-close').addEventListener('click', function () {
      $('file-view').style.display = 'none';
      loadFiles(state.path);
    });

    $('sys-refresh').addEventListener('click', loadInfo);

    await loadInfo();
    if (state.distro) loadFiles('/root');
  });
})();
