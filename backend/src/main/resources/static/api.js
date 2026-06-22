// =================================================================
// AI Parking Induction Platform - API client
// 动态 host(支持局域网同学访问),统一鉴权 + Toast + 错误处理
// =================================================================
const _API_HOST = window.location.host || '127.0.0.1:8082';
const API_BASE = `${window.location.protocol}//${_API_HOST}/api`;

const Api = {
  base: API_BASE,

  getUser() {
    try {
      const s = localStorage.getItem('asc_user');
      return s ? JSON.parse(s) : null;
    } catch (e) { return null; }
  },

  isLoggedIn() {
    return !!this.getUser();
  },

  async request(path, options = {}) {
    const user = this.getUser();
    const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
    if (user && user.token) headers['Authorization'] = 'Bearer ' + user.token;
    const url = path.startsWith('http') ? path : (this.base + path);
    let resp;
    try {
      resp = await fetch(url, { ...options, headers });
    } catch (e) {
      Toast.error('网络错误: ' + e.message);
      throw e;
    }
    let json;
    try { json = await resp.json(); } catch (e) {
      Toast.error('响应不是 JSON, status=' + resp.status);
      throw e;
    }
    if (json && json.code !== undefined && json.code !== 0 && json.code !== 200) {
      if (json.code === 401) {
        localStorage.removeItem('asc_user');
        if (!location.pathname.endsWith('/login.html')) location.href = '/login.html';
      } else {
        Toast.error(json.message || '请求失败');
      }
      throw new Error(json.message || 'Request failed');
    }
    return json.data !== undefined ? json.data : json;
  },

  get(path)             { return this.request(path, { method: 'GET' }); },
  post(path, body)      { return this.request(path, { method: 'POST', body: JSON.stringify(body || {}) }); },
  put(path, body)       { return this.request(path, { method: 'PUT', body: JSON.stringify(body || {}) }); },
  delete(path)          { return this.request(path, { method: 'DELETE' }); },

  // ===== 业务接口 =====
  health:        ()         => Api.get('/health'),
  login:         (u, p)     => Api.post('/users/login', { username: u, password: p }),
  listUsers:     ()         => Api.get('/users'),
  createUser:    (b)        => Api.post('/users', b),
  updateUser:    (id, b)    => Api.put('/users/' + id, b),
  deleteUser:    (id)       => Api.delete('/users/' + id),
  toggleUser:    (id)       => Api.post('/users/' + id + '/toggle'),

  // 停车场
  listParkingLots:    (q)   => Api.get('/parking-lots' + (q ? '?' + new URLSearchParams(q).toString() : '')),
  getParkingLot:      (id)  => Api.get('/parking-lots/' + id),
  createParkingLot:   (b)   => Api.post('/parking-lots', b),
  updateParkingLot:   (id, b) => Api.put('/parking-lots/' + id, b),
  deleteParkingLot:   (id)  => Api.delete('/parking-lots/' + id),
  liveParkingLot:     (id)  => Api.get('/parking-lots/' + id + '/live'),
  kpiParkingLot:      (id, hours) => Api.get('/parking-lots/' + id + '/kpi?hours=' + (hours || 24)),
  tickParkingLot:     (id)  => Api.post('/parking-lots/' + id + '/tick'),
  setStrategy:        (id, code) => Api.post('/parking-lots/' + id + '/strategy', { strategyCode: code }),

  // 诱导策略
  listStrategies:     (q)   => Api.get('/strategies' + (q ? '?' + new URLSearchParams(q).toString() : '')),
  getStrategy:        (id)  => Api.get('/strategies/' + id),
  createStrategy:     (b)   => Api.post('/strategies', b),
  updateStrategy:     (id, b) => Api.put('/strategies/' + id, b),
  deleteStrategy:     (id)  => Api.delete('/strategies/' + id),
  applyStrategy:      (id, b) => Api.post('/strategies/' + id + '/apply', b),

  // 手动控制
  controlLot:         (b)   => Api.post('/control/lot', b),
  controlRate:        (b)   => Api.post('/control/rate', b),

  // 算法市场
  listAlgoMarket:     ()    => Api.get('/algo/market/list'),
  uploadAlgo:         async (file) => {
    const fd = new FormData(); fd.append('file', file);
    return Api.request('/algo/market/upload', { method: 'POST', body: fd, headers: {} });
  },
  deleteAlgo:         (code) => Api.delete('/algo/market/' + code),
  runAlgo:            (code, params) => Api.post('/algo/market/' + code + '/run', params || {}),

  // 算法任务
  listAlgoTasks:      (q)   => Api.get('/algorithm-tasks' + (q ? '?' + new URLSearchParams(q).toString() : '')),
  triggerAlgoTask:    (b)   => Api.post('/algorithm-tasks', b),
  stopAlgoTask:       (id)  => Api.post('/algorithm-tasks/' + id + '/stop'),

  // 日志
  listLogs:           (q)   => Api.get('/logs' + (q ? '?' + new URLSearchParams(q).toString() : '')),

  // 系统设置
  getSettings:        ()    => Api.get('/settings'),
  updateSettings:     (b)   => Api.put('/settings', b),

  // 备份
  listBackups:        (q)   => Api.get('/backups' + (q ? '?' + new URLSearchParams(q).toString() : '')),
  createBackup:       (b)   => Api.post('/backups', b),
  deleteBackup:       (code) => Api.delete('/backups/' + code),
};

// =================================================================
// Toast
// =================================================================
const Toast = {
  show(msg, type = 'info', ms = 2500) {
    const old = document.getElementById('__toast');
    if (old) old.remove();
    const el = document.createElement('div');
    el.id = '__toast';
    el.className = 'toast toast-' + type;
    el.textContent = msg;
    document.body.appendChild(el);
    setTimeout(() => el.remove(), ms);
  },
  success(m) { this.show(m, 'success'); },
  error(m)   { this.show(m, 'error', 4000); },
  info(m)    { this.show(m, 'info'); },
};

// =================================================================
// Auth gate
// =================================================================
(function guard() {
  const path = location.pathname;
  if (path.endsWith('/login.html')) return;
  if (!Api.isLoggedIn()) {
    location.href = '/login.html';
  }
})();

// =================================================================
// Top nav renderer
// =================================================================
function renderTopNav(active) {
  const user = Api.getUser() || {};
  const display = user.realName || user.username || 'Guest';
  const initial = (display || 'G').slice(0, 1).toUpperCase();
  const items = [
    { key: 'index',     label: '实时监控',  icon: 'bi-speedometer2',   href: '/index.html' },
    { key: 'parking',   label: '停车场管理', icon: 'bi-building-fill',  href: '/parking.html' },
    { key: 'strategy',  label: '诱导策略',   icon: 'bi-diagram-3-fill', href: '/strategy.html' },
    { key: 'algorithm', label: '算法市场',   icon: 'bi-cpu-fill',       href: '/algorithm.html' },
    { key: 'log',       label: '操作日志',   icon: 'bi-journal-text',   href: '/log.html' },
    { key: 'user',      label: '用户管理',   icon: 'bi-people-fill',    href: '/user.html' },
    { key: 'setting',   label: '系统设置',   icon: 'bi-sliders',        href: '/setting.html' },
  ];
  return `
    <div class="topnav">
      <div class="topnav-brand">
        <div class="topnav-brand-icon"><i class="bi bi-hexagon-fill"></i></div>
        <div>AI 停车诱导平台</div>
      </div>
      <div class="topnav-menu">
        ${items.map(i => `<a href="${i.href}" class="${i.key === active ? 'active' : ''}"><i class="bi ${i.icon}"></i>${i.label}</a>`).join('')}
      </div>
      <div class="topnav-user">
        <div class="topnav-user-avatar">${initial}</div>
        <div>${display}</div>
        <a href="javascript:void(0)" onclick="logout()" style="color:rgba(255,255,255,0.85);margin-left:8px;"><i class="bi bi-box-arrow-right"></i> 退出</a>
      </div>
    </div>
  `;
}

function logout() {
  localStorage.removeItem('asc_user');
  location.href = '/login.html';
}
