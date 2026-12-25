/* Demo mini-program exercising the GiftMiniProgram native bridge. */
(function () {
  'use strict';

  var api = window.GiftMiniProgram;
  var logEl = document.getElementById('log');
  var envEl = document.getElementById('env');
  var lines = [];
  var tabBarVisible = false;
  var landscape = false;

  function log(message, value) {
    var line = '[' + new Date().toLocaleTimeString() + '] ' + message;
    if (value !== undefined) {
      line += '\n  ' + JSON.stringify(value, null, 2).replace(/\n/g, '\n  ');
    }
    lines.unshift(line);
    lines = lines.slice(0, 18);
    logEl.textContent = lines.join('\n\n');
  }

  function run(label, promise) {
    return Promise.resolve(promise)
      .then(function (result) {
        log(label + ' ✓', result);
        return result;
      })
      .catch(function (error) {
        log(label + ' ✗', String(error && error.message || error));
        return null;
      });
  }

  api.on('back', function () {
    log('收到原生返回事件 back');
  });
  api.on('tabBarTap', function (data) {
    log('原生底栏点击', data);
  });
  api.on('pullToRefresh', function () {
    log('收到下拉刷新事件');
    setTimeout(function () { run('stopPullToRefresh', api.stopPullToRefresh()); }, 500);
  });
  api.on('themeChange', function (data) {
    log('主题变化', data);
  });
  api.on('layoutChange', function (data) {
    log('布局变化', data);
  });
  api.on('menuTap', function (data) {
    log('标题栏右侧按钮', data);
  });
  api.on('glassComponentTap', function (data) {
    log('原生玻璃组件点击', data);
  });
  api.on('glassComponentChange', function (data) {
    log('原生玻璃组件变化', data);
    if (data.id === 'glass-mode') {
      run('updateGlassComponent', api.updateGlassComponent({
        id: 'glass-mode',
        props: { selectedIndex: data.index }
      }));
    }
    if (data.id === 'glass-switch') {
      run('updateGlassComponent', api.updateGlassComponent({
        id: 'glass-switch',
        props: { checked: data.checked }
      }));
    }
  });
  api.on('glassComponentInput', function (data) {
    log('原生玻璃搜索输入', data);
  });

  run('getSystemInfo', api.getSystemInfo()).then(function (info) {
    if (info) {
      envEl.textContent = 'app ' + info.appVersion + ' · ' + info.language + ' · ' +
        info.theme + ' · ' + info.deviceWidth + '×' + info.deviceHeight + 'dp';
    }
  });

  var actions = {
    toast: function () {
      return api.showToast({ title: '来自 Web 的原生提示', icon: 'success', duration: 1800 });
    },
    loading: function () {
      return api.showLoading({ title: '正在加载…' }).then(function () {
        setTimeout(function () { run('hideLoading', api.hideLoading()); }, 1200);
      });
    },
    dialog: function () {
      return api.showDialog({
        title: '原生玻璃对话框',
        content: '这条消息由 Web 页面通过 GiftMiniProgram.showDialog 唤起。',
        confirmText: '确定',
        cancelText: '取消'
      });
    },
    sheet: function () {
      return api.showActionSheet({
        title: '选择一项',
        items: ['选项 A', '选项 B', '选项 C'],
        cancelText: '取消'
      });
    },
    title: function () {
      return api.setNavigationBar({
        title: '标题由 Web 设置',
        rightText: '重置',
        showBackButton: true
      });
    },
    tabbar: function () {
      tabBarVisible = !tabBarVisible;
      if (!tabBarVisible) {
        return api.setTabBar({ visible: false });
      }
      return api.setTabBar({
        visible: true,
        list: [
          { text: '组件' },
          { text: '功能' },
          { text: '布局' }
        ]
      });
    },
    pull: function () {
      return api.setPullToRefresh({ enabled: true }).then(function () {
        api.showToast({ title: '下拉页面试试' });
      });
    },
    back: function () {
      return api.navigateBack();
    },
    storage: function () {
      return api.setStorage({ key: 'demo', data: { visits: 1, from: 'web' } })
        .then(function () { return api.getStorage({ key: 'demo' }); });
    },
    clipboard: function () {
      return api.setClipboard({ text: 'Hello from GiftMiniProgram' })
        .then(function () { return api.getClipboard(); });
    },
    share: function () {
      return api.share({
        title: '万事屋小程序',
        text: '原生能力演示',
        url: window.location.href
      });
    },
    vibrate: function () {
      return api.vibrate({ duration: 30 });
    },
    star: function () {
      return api.getStar().then(function (res) {
        return api.setStar({ starred: !res.starred });
      });
    },
    request: function () {
      return api.request({ url: '/api/health', method: 'GET' });
    },
    'open-other': function () {
      return api.navigateTo({ id: 'quick-note' });
    },
    system: function () {
      return api.getSystemInfo();
    },
    'layout-compact': function () {
      return api.setLayout({
        fullscreen: false,
        cornerRadius: 24,
        backgroundColor: '#f4f5f8',
        statusBarStyle: 'dark',
        contentInset: { top: 8, bottom: 8, left: 8, right: 8 }
      });
    },
    'layout-wide': function () {
      return api.setLayout({
        fullscreen: true,
        cornerRadius: 0,
        statusBarStyle: 'light',
        contentInset: { top: 0, bottom: 0, left: 0, right: 0 }
      });
    },
    insets: function () {
      return api.getSafeAreaInsets();
    },
    orientation: function () {
      landscape = !landscape;
      return api.setScreenOrientation({ orientation: landscape ? 'landscape' : 'portrait' });
    },
    'glass-layer': function () {
      return api.setGlassComponents({
        components: [
          {
            id: 'glass-card',
            type: 'card',
            dock: 'top',
            props: { title: 'Miuix 液态玻璃', content: '由原生 Compose 渲染，实时采样 Web 内容。' }
          },
          {
            id: 'glass-mode',
            type: 'segmented',
            dock: 'top',
            props: { items: ['组件', '功能', '布局'], selectedIndex: 0 }
          },
          {
            id: 'glass-chips',
            type: 'chips',
            dock: 'bottom',
            props: { items: ['透明', '高光', '折射'], selectedIndex: 1 }
          },
          {
            id: 'glass-switch',
            type: 'switch',
            dock: 'bottom',
            props: { text: '启用玻璃高光', checked: true }
          },
          {
            id: 'glass-slider',
            type: 'slider',
            dock: 'bottom',
            props: { text: '模糊强度', min: 0, max: 100, value: 42, steps: 10 }
          },
          {
            id: 'glass-search',
            type: 'search',
            dock: 'bottom',
            props: { label: '玻璃搜索框' }
          },
          {
            id: 'glass-ok',
            type: 'button',
            dock: 'bottom',
            props: { text: '玻璃操作按钮' }
          }
        ]
      });
    },
    'glass-toolbar': function () {
      return api.setGlassComponents({
        components: [
          {
            id: 'glass-tools',
            type: 'toolbar',
            dock: 'top',
            props: {
              actions: [
                { icon: 'add', text: '新增', action: 'add' },
                { icon: 'share', text: '分享', action: 'share' },
                { icon: 'settings', text: '设置', action: 'settings' }
              ]
            }
          },
          {
            id: 'glass-fab',
            type: 'fab',
            dock: 'bottom',
            props: { icon: 'add', text: '新建', align: 'end' }
          }
        ]
      });
    },
    'glass-sheet': function () {
      return api.showGlassBottomSheet({
        title: '渐进模糊玻璃面板',
        items: ['玻璃卡片', '分段标签', '悬浮工具栏', '底栏胶囊']
      });
    },
    'glass-clear': function () {
      return api.clearGlassComponents();
    }
  };

  document.addEventListener('click', function (event) {
    var button = event.target.closest('button[data-action]');
    if (!button) return;
    var action = button.getAttribute('data-action');
    if (actions[action]) {
      run(action, actions[action]());
    }
  });
})();
