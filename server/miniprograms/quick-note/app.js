/* Quick note mini-program: native layout, storage, clipboard and star APIs. */
(function () {
  'use strict';

  var api = window.GiftMiniProgram;
  var note = document.getElementById('note');
  var status = document.getElementById('status');

  function setStatus(text) { status.textContent = text; }

  api.setLayout({ cornerRadius: 28, fullscreen: false });
  api.setNavigationBar({ title: '随手记', rightText: '演示' });

  api.getStorage({ key: 'note' }).then(function (res) {
    if (res && res.data) note.value = String(res.data);
  }).catch(function () {});

  document.getElementById('save').addEventListener('click', function () {
    api.setStorage({ key: 'note', data: note.value })
      .then(function () {
        setStatus('已保存到原生存储');
        return api.showToast({ title: '已保存', icon: 'success' });
      })
      .catch(function (err) { setStatus('保存失败：' + err.message); });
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
