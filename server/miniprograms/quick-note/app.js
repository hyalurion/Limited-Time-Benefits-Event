/* Quick note mini-program: native layout, storage, clipboard and star APIs. */
(function () {
  'use strict';

  var api = window.GiftMiniProgram;
  var note = document.getElementById('note');
  var status = document.getElementById('status');
  var saveTimer = null;

  function setStatus(text) { status.textContent = text; }

  function saveNote(showToast) {
    return api.setStorage({ key: 'note', data: note.value })
      .then(function () {
        setStatus('已保存到原生存储 · ' + note.value.length + ' 字');
        if (showToast) return api.showToast({ title: '已保存', icon: 'success' });
      })
      .catch(function (err) { setStatus('保存失败：' + err.message); });
  }

  api.setLayout({ cornerRadius: 28, fullscreen: false });
  api.setNavigationBar({ title: '随手记', rightText: '演示' });

  // getStorage resolves the stored value itself (not an object with a `data` field).
  api.getStorage({ key: 'note' }).then(function (value) {
    if (value === undefined || value === null) {
      setStatus('暂无已保存内容');
      return;
    }
    note.value = typeof value === 'string' ? value : JSON.stringify(value);
    setStatus('已恢复上次保存的内容 · ' + note.value.length + ' 字');
  }).catch(function (err) { setStatus('读取失败：' + err.message); });

  // Debounced auto-save so edits are not lost when leaving the mini-program.
  note.addEventListener('input', function () {
    setStatus('正在编辑…');
    if (saveTimer !== null) clearTimeout(saveTimer);
    saveTimer = setTimeout(function () {
      saveTimer = null;
      saveNote(false);
    }, 600);
  });

  document.getElementById('save').addEventListener('click', function () {
    if (saveTimer !== null) {
      clearTimeout(saveTimer);
      saveTimer = null;
    }
    return saveNote(true);
  });

  document.getElementById('copy').addEventListener('click', function () {
    api.setClipboard({ text: note.value })
      .then(function () { setStatus('已复制到剪贴板'); })
      .catch(function (err) { setStatus('复制失败：' + err.message); });
  });

  document.getElementById('star').addEventListener('click', function () {
    api.getStar().then(function (res) {
      return api.setStar({ starred: !res.starred });
    }).then(function (res) {
      setStatus(res.starred ? '已收藏「随手记」' : '已取消收藏');
    }).catch(function (err) { setStatus('收藏失败：' + err.message); });
  });
})();
