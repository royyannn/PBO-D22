let appState = null;
let selectedStrategyIndex = 0;
let distStatusFilter = 'ALL';
let donationItemSeq = 0;

const VIEW_META = {
  dashboard: ['Dashboard', 'Ringkasan penyelamatan & penyaluran makanan berlebih'],
  stock: ['Stok Makanan', 'Daftar makanan layak salur urut batas konsumsi terdekat (FEFO)'],
  distributions: ['Distribusi', 'Rencanakan alokasi, konfirmasi pengiriman, atau batalkan distribusi'],
  directory: ['Donatur & Penerima', 'Kelola mitra donatur serta daftar keluarga dan lembaga penerima'],
  reports: ['Laporan & Riwayat', 'Evaluasi tingkat penyelamatan, pemborosan, dan riwayat donasi']
};

document.addEventListener('DOMContentLoaded', () => {
  document.querySelectorAll('.nav-item').forEach(btn => {
    btn.addEventListener('click', () => {
      switchView(btn.dataset.view);
      document.getElementById('sidebar').classList.remove('open');
    });
  });

  document.getElementById('menu-toggle').addEventListener('click', () => {
    document.getElementById('sidebar').classList.toggle('open');
  });

  fetchState();
});

function switchView(view) {
  document.querySelectorAll('.nav-item').forEach(b => b.classList.toggle('active', b.dataset.view === view));
  document.querySelectorAll('.view').forEach(v => v.classList.toggle('active', v.id === 'view-' + view));
  const meta = VIEW_META[view] || ['FoodRescue', ''];
  document.getElementById('page-title').textContent = meta[0];
  document.getElementById('page-subtitle').textContent = meta[1];
}

async function api(url, method = 'GET', body = null) {
  const opts = { method, headers: {} };
  if (body !== null) {
    opts.headers['Content-Type'] = 'application/json';
    opts.body = JSON.stringify(body);
  }
  const res = await fetch(url, opts);
  const data = await res.json();
  if (!res.ok || data.ok === false) {
    throw new Error(data.error || 'Terjadi kesalahan pada server.');
  }
  return data;
}

async function fetchState() {
  try {
    appState = await api('/api/state');
    renderAll();
  } catch (e) {
    showToast(e.message, 'error');
  }
}

function applyResponseState(res) {
  if (res.state) {
    appState = res.state;
    renderAll();
  }
  if (res.message) showToast(res.message, 'success');
}

function renderAll() {
  if (!appState) return;
  document.getElementById('sim-clock').textContent = appState.now;
  document.getElementById('badge-stock').textContent = appState.stock.length;
  const plannedCount = appState.distributions.filter(d => d.statusCode === 'PLANNED').length;
  document.getElementById('badge-planned').textContent = plannedCount;

  renderDashboard();
  renderStock();
  renderDistributions();
  renderDirectory();
  renderReports();
}

function renderDashboard() {
  const r = appState.report;
  document.getElementById('kpi-rescue-rate').textContent = r.rescueRate.toFixed(1) + '%';
  document.getElementById('kpi-delivered').textContent = `${r.deliveredPortions} porsi terkirim`;
  document.getElementById('kpi-remaining').textContent = r.remainingPortions;
  document.getElementById('kpi-donated').textContent = `dari ${r.donatedPortions} porsi didonasikan`;
  document.getElementById('kpi-planned').textContent = r.plannedPortions;
  document.getElementById('kpi-wasted').textContent = r.wastedPortions;
  document.getElementById('kpi-waste-rate').textContent = `${r.wasteRate.toFixed(1)}% tingkat pemborosan`;

  const total = Math.max(1, r.donatedPortions);
  const bar = document.getElementById('composition-bar');
  bar.innerHTML = r.donatedPortions === 0 ? '' : `
    <div class="bar-seg seg-delivered" style="width:${(r.deliveredPortions / total) * 100}%" title="Terkirim: ${r.deliveredPortions}"></div>
    <div class="bar-seg seg-planned" style="width:${(r.plannedPortions / total) * 100}%" title="Direncanakan: ${r.plannedPortions}"></div>
    <div class="bar-seg seg-remaining" style="width:${(r.remainingPortions / total) * 100}%" title="Tersedia: ${r.remainingPortions}"></div>
    <div class="bar-seg seg-wasted" style="width:${(r.wastedPortions / total) * 100}%" title="Terbuang: ${r.wastedPortions}"></div>
  `;

  const urgentEl = document.getElementById('dash-urgent-stock');
  const urgent = appState.stock.slice(0, 5);
  urgentEl.innerHTML = urgent.length === 0
    ? '<div class="empty-state">Belum ada stok layak salur. Muat data demo atau catat donasi baru.</div>'
    : urgent.map(i => `
      <div class="list-item">
        <div class="list-item-main">
          <div class="list-item-title">
            <span>${esc(i.name)}</span>
            ${urgencyBadge(i.urgency)}
            ${i.requiresColdStorage ? '<span class="badge badge-sky">❄️ Dingin</span>' : ''}
          </div>
          <div class="list-item-sub">${esc(i.donorName)} • ${i.remainingPortions}/${i.totalPortions} porsi • Sisa ${formatMinutes(i.minutesRemaining)}</div>
        </div>
      </div>
    `).join('');

  const recentEl = document.getElementById('dash-recent-dist');
  const recent = [...appState.distributions].reverse().slice(0, 5);
  recentEl.innerHTML = recent.length === 0
    ? '<div class="empty-state">Belum ada distribusi. Buka menu Distribusi untuk menyusun rencana.</div>'
    : recent.map(d => `
      <div class="list-item">
        <div class="list-item-main">
          <div class="list-item-title">
            <span>${d.portions} porsi ${esc(d.foodName)}</span>
            ${statusBadge(d.statusCode, d.statusLabel)}
          </div>
          <div class="list-item-sub">Kepada: ${esc(d.recipientName)} • ${d.plannedAt}</div>
        </div>
        ${d.statusCode === 'PLANNED' ? `<button class="btn btn-xs btn-primary" onclick="confirmDistribution('${d.id}')">Konfirmasi</button>` : ''}
      </div>
    `).join('');
}

function renderStock() {
  const q = (document.getElementById('stock-search').value || '').toLowerCase();
  const urg = document.getElementById('stock-filter-urgency').value;
  const filtered = appState.stock.filter(i => {
    const matchText = !q || i.name.toLowerCase().includes(q) || i.donorName.toLowerCase().includes(q) || i.category.toLowerCase().includes(q);
    const matchUrg = urg === 'ALL' || i.urgency === urg;
    return matchText && matchUrg;
  });

  const tbody = document.getElementById('stock-tbody');
  if (filtered.length === 0) {
    tbody.innerHTML = '<tr><td colspan="8"><div class="empty-state">Tidak ada stok layak salur yang cocok.</div></td></tr>';
    return;
  }

  tbody.innerHTML = filtered.map(i => `
    <tr>
      <td><code>${esc(i.id)}</code></td>
      <td><strong>${esc(i.name)}</strong></td>
      <td>${esc(i.category)}</td>
      <td>${esc(i.donorName)}</td>
      <td><strong>${i.remainingPortions}</strong> / ${i.totalPortions}</td>
      <td>${esc(i.deadline)} <div class="muted">${formatMinutes(i.minutesRemaining)}</div></td>
      <td>${i.requiresColdStorage ? '<span class="badge badge-sky">❄️ Wajib Kulkas</span>' : '<span class="badge badge-slate">Suhu Ruang</span>'}</td>
      <td>${urgencyBadge(i.urgency)}</td>
    </tr>
  `).join('');
}

function renderDistributions() {
  const grid = document.getElementById('strategy-grid');
  grid.innerHTML = appState.strategies.map(s => `
    <div class="strategy-option ${s.index === selectedStrategyIndex ? 'selected' : ''}" onclick="selectStrategy(${s.index})">
      <h4>${esc(s.name)}</h4>
      <p>${esc(s.description)}</p>
    </div>
  `).join('');

  const filtered = appState.distributions.filter(d => distStatusFilter === 'ALL' || d.statusCode === distStatusFilter);
  const tbody = document.getElementById('dist-tbody');
  if (filtered.length === 0) {
    tbody.innerHTML = '<tr><td colspan="7"><div class="empty-state">Belum ada catatan distribusi pada filter ini.</div></td></tr>';
    return;
  }

  tbody.innerHTML = [...filtered].reverse().map(d => `
    <tr>
      <td><code>${esc(d.id)}</code></td>
      <td><strong>${esc(d.recipientName)}</strong><div class="muted">${esc(d.recipientType)}</div></td>
      <td>${esc(d.foodName)}<div class="muted">${esc(d.category)}</div></td>
      <td><strong>${d.portions}</strong> porsi</td>
      <td>${esc(d.plannedAt)}${d.deliveredAt ? `<div class="muted">Terkirim: ${esc(d.deliveredAt)}</div>` : ''}</td>
      <td>${statusBadge(d.statusCode, d.statusLabel)}</td>
      <td>
        ${d.statusCode === 'PLANNED' ? `
          <div style="display:flex;gap:6px;">
            <button class="btn btn-xs btn-primary" onclick="confirmDistribution('${d.id}')">Konfirmasi</button>
            <button class="btn btn-xs btn-danger-outline" onclick="cancelDistribution('${d.id}')">Batalkan</button>
          </div>
        ` : '<span class="muted">-</span>'}
      </td>
    </tr>
  `).join('');
}

function renderDirectory() {
  document.getElementById('count-donors').textContent = appState.donors.length;
  document.getElementById('count-recipients').textContent = appState.recipients.length;

  const donorsEl = document.getElementById('donors-list');
  donorsEl.innerHTML = appState.donors.length === 0
    ? '<div class="empty-state">Belum ada donatur terdaftar.</div>'
    : appState.donors.map(d => `
      <div class="list-item">
        <div class="list-item-main">
          <div class="list-item-title">
            <span>${esc(d.name)}</span>
            <span class="badge badge-emerald">${esc(d.type)}</span>
          </div>
          <div class="list-item-sub">${esc(d.detail)} • ${esc(d.address)} • ${esc(d.contact)}</div>
        </div>
        <code>${esc(d.id)}</code>
      </div>
    `).join('');

  const recipients = [...appState.recipients].sort((a, b) => b.priority - a.priority);
  const recEl = document.getElementById('recipients-list');
  recEl.innerHTML = recipients.length === 0
    ? '<div class="empty-state">Belum ada penerima terdaftar.</div>'
    : recipients.map(r => `
      <div class="list-item">
        <div class="list-item-main">
          <div class="list-item-title">
            <span>${esc(r.name)}</span>
            <span class="badge badge-slate">${esc(r.typeLabel)}</span>
            <span class="badge badge-emerald">Prioritas ${r.priority}</span>
            ${r.coldStorage ? '<span class="badge badge-sky">❄️ Punya Kulkas</span>' : ''}
          </div>
          <div class="list-item-sub">Kebutuhan: ${r.receivedToday}/${r.dailyDemand} porsi hari ini • Level ${r.needLevel}/5 • ${esc(r.address)}</div>
        </div>
        <code>${esc(r.id)}</code>
      </div>
    `).join('');
}

function renderReports() {
  const r = appState.report;
  const rows = [
    ['Donatur terdaftar', r.donors],
    ['Penerima terdaftar', r.recipients],
    ['Total porsi didonasikan', r.donatedPortions],
    ['Porsi terkirim', r.deliveredPortions],
    ['Porsi direncanakan', r.plannedPortions],
    ['Porsi masih tersedia', r.remainingPortions],
    ['Porsi terbuang', r.wastedPortions],
    ['Tingkat penyelamatan', r.rescueRate.toFixed(1) + '%'],
    ['Tingkat pemborosan', r.wasteRate.toFixed(1) + '%']
  ];
  document.getElementById('report-summary-list').innerHTML = rows.map(row => `
    <div class="report-row"><span>${row[0]}</span><strong>${row[1]}</strong></div>
  `).join('');

  const histEl = document.getElementById('donations-history');
  histEl.innerHTML = appState.donations.length === 0
    ? '<div class="empty-state">Belum ada riwayat donasi.</div>'
    : [...appState.donations].reverse().map(don => `
      <div class="list-item">
        <div class="list-item-main">
          <div class="list-item-title">
            <span>${esc(don.donorName)}</span>
            <span class="badge badge-emerald">${don.totalPortions} porsi</span>
          </div>
          <div class="list-item-sub">${don.donatedAt} • ${don.items.map(i => `${esc(i.name)} (${i.totalPortions})`).join(', ')}</div>
        </div>
        <code>${esc(don.id)}</code>
      </div>
    `).join('');
}

// ------------------------------------------------------------------ Actions

function selectStrategy(idx) {
  selectedStrategyIndex = idx;
  document.getElementById('plan-preview-box').classList.add('hidden');
  renderDistributions();
}

function setDistFilter(status, btn) {
  distStatusFilter = status;
  document.querySelectorAll('#dist-tabs .tab').forEach(t => t.classList.toggle('active', t === btn));
  renderDistributions();
}

async function previewDistribution() {
  try {
    const res = await api('/api/distributions/preview', 'POST', { strategyIndex: selectedStrategyIndex });
    const box = document.getElementById('plan-preview-box');
    box.classList.remove('hidden');
    if (!res.allocations || res.allocations.length === 0) {
      box.innerHTML = '<div class="empty-state">Tidak ada alokasi yang dapat dibuat (stok habis / kebutuhan terpenuhi / tidak cocok).</div>';
      return;
    }
    box.innerHTML = `
      <h4 style="margin-bottom:8px;">Preview Rencana (${esc(res.strategyName)}) — ${res.allocations.length} alokasi</h4>
      <div class="list-stack">
        ${res.allocations.map(a => `
          <div class="list-item">
            <div class="list-item-main">
              <div class="list-item-title">
                <span>${a.portions} porsi ${esc(a.itemName)} → ${esc(a.recipientName)}</span>
                ${urgencyBadge(a.urgency)}
              </div>
              <div class="list-item-sub">${esc(a.category)} • ${esc(a.recipientType)} (Prioritas ${a.priority})</div>
            </div>
          </div>
        `).join('')}
      </div>
    `;
  } catch (e) {
    showToast(e.message, 'error');
  }
}

async function executeDistribution() {
  try {
    const res = await api('/api/distributions/execute', 'POST', { strategyIndex: selectedStrategyIndex });
    document.getElementById('plan-preview-box').classList.add('hidden');
    applyResponseState(res);
  } catch (e) {
    showToast(e.message, 'error');
  }
}

async function confirmDistribution(id) {
  try {
    applyResponseState(await api('/api/distributions/confirm', 'POST', { id }));
  } catch (e) {
    showToast(e.message, 'error');
  }
}

async function cancelDistribution(id) {
  try {
    applyResponseState(await api('/api/distributions/cancel', 'POST', { id }));
  } catch (e) {
    showToast(e.message, 'error');
  }
}

async function advanceClock(hours) {
  try {
    applyResponseState(await api('/api/clock/advance', 'POST', { hours }));
  } catch (e) {
    showToast(e.message, 'error');
  }
}

async function submitCustomClock(e) {
  e.preventDefault();
  const hours = parseInt(document.getElementById('clock-hours').value, 10);
  closeModal('modal-clock');
  await advanceClock(hours);
}

async function expireStock() {
  try {
    applyResponseState(await api('/api/stock/expire', 'POST', {}));
  } catch (e) {
    showToast(e.message, 'error');
  }
}

async function loadDemoData() {
  try {
    applyResponseState(await api('/api/demo', 'POST', {}));
  } catch (e) {
    showToast(e.message, 'error');
  }
}

async function saveData() {
  try {
    applyResponseState(await api('/api/save', 'POST', {}));
  } catch (e) {
    showToast(e.message, 'error');
  }
}

// ------------------------------------------------------------------ Modals & Forms

function openModal(id) {
  document.getElementById(id).classList.remove('hidden');
}

function closeModal(id) {
  document.getElementById(id).classList.add('hidden');
}

function toggleDonorFields() {
  const type = document.getElementById('donor-type').value;
  document.getElementById('donor-field-cuisine').classList.toggle('hidden', type !== 'RESTAURANT');
  document.getElementById('donor-field-stars').classList.toggle('hidden', type !== 'HOTEL');
  document.getElementById('donor-field-branch').classList.toggle('hidden', type !== 'SUPERMARKET');
}

async function submitDonor(e) {
  e.preventDefault();
  const payload = {
    type: document.getElementById('donor-type').value,
    name: document.getElementById('donor-name').value,
    address: document.getElementById('donor-address').value,
    contact: document.getElementById('donor-contact').value,
    cuisine: document.getElementById('donor-cuisine').value,
    stars: parseInt(document.getElementById('donor-stars').value || '3', 10),
    branch: document.getElementById('donor-branch').value
  };
  try {
    const res = await api('/api/donors', 'POST', payload);
    closeModal('modal-donor');
    e.target.reset();
    toggleDonorFields();
    applyResponseState(res);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function toggleRecipientFields() {
  const type = document.getElementById('rec-type').value;
  document.getElementById('rec-family-fields').classList.toggle('hidden', type !== 'FAMILY');
  document.getElementById('rec-inst-fields').classList.toggle('hidden', type !== 'INSTITUTION');
}

async function submitRecipient(e) {
  e.preventDefault();
  const payload = {
    type: document.getElementById('rec-type').value,
    name: document.getElementById('rec-name').value,
    address: document.getElementById('rec-address').value,
    needLevel: parseInt(document.getElementById('rec-need').value, 10),
    coldStorage: document.getElementById('rec-cold').checked,
    members: parseInt(document.getElementById('rec-members').value || '1', 10),
    hasToddler: document.getElementById('rec-toddler').checked,
    hasElderly: document.getElementById('rec-elderly').checked,
    institutionType: document.getElementById('rec-inst-type').value,
    beneficiaries: parseInt(document.getElementById('rec-beneficiaries').value || '10', 10)
  };
  try {
    const res = await api('/api/recipients', 'POST', payload);
    closeModal('modal-recipient');
    e.target.reset();
    toggleRecipientFields();
    applyResponseState(res);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function openDonationModal() {
  if (!appState || appState.donors.length === 0) {
    showToast('Belum ada donatur. Daftarkan donatur terlebih dahulu di menu Donatur & Penerima.', 'error');
    return;
  }
  const sel = document.getElementById('don-donor-id');
  sel.innerHTML = appState.donors.map(d => `<option value="${esc(d.id)}">${esc(d.name)} (${esc(d.type)})</option>`).join('');
  document.getElementById('donation-items-container').innerHTML = '';
  addDonationItemRow();
  openModal('modal-donation');
}

function addDonationItemRow() {
  const seq = ++donationItemSeq;
  const container = document.getElementById('donation-items-container');
  const row = document.createElement('div');
  row.className = 'don-item-card';
  row.id = 'don-item-' + seq;
  row.innerHTML = `
    <div class="don-item-grid">
      <div class="form-group" style="margin:0">
        <label>Kategori</label>
        <select class="item-cat" onchange="toggleChilledOption(${seq}, this.value)">
          <option value="COOKED">Makanan Matang</option>
          <option value="BAKERY">Roti &amp; Kue</option>
          <option value="PACKAGED">Kemasan</option>
          <option value="FRESH">Bahan Segar</option>
        </select>
      </div>
      <div class="form-group" style="margin:0">
        <label>Nama Makanan</label>
        <input type="text" class="item-name" required placeholder="Contoh: Nasi Box Ayam" />
      </div>
      <div class="form-group" style="margin:0">
        <label>Porsi</label>
        <input type="number" class="item-portions" min="1" max="100000" value="15" required />
      </div>
      <div class="form-group" style="margin:0">
        <label>Batas (Jam)</label>
        <input type="number" class="item-hours" min="1" max="720" value="6" required />
      </div>
    </div>
    <div class="don-item-footer">
      <label class="checkbox-label hidden" id="chilled-wrap-${seq}">
        <input type="checkbox" class="item-chilled" /> Perlu disimpan dingin (kulkas)
      </label>
      <button type="button" class="btn btn-xs btn-danger-outline" onclick="removeDonationItemRow(${seq})">Hapus</button>
    </div>
  `;
  container.appendChild(row);
}

function toggleChilledOption(seq, cat) {
  document.getElementById('chilled-wrap-' + seq).classList.toggle('hidden', cat !== 'PACKAGED');
}

function removeDonationItemRow(seq) {
  const container = document.getElementById('donation-items-container');
  if (container.children.length <= 1) return;
  const el = document.getElementById('don-item-' + seq);
  if (el) el.remove();
}

async function submitDonation(e) {
  e.preventDefault();
  const donorId = document.getElementById('don-donor-id').value;
  const rows = document.querySelectorAll('#donation-items-container .don-item-card');
  const items = Array.from(rows).map(r => ({
    category: r.querySelector('.item-cat').value,
    name: r.querySelector('.item-name').value,
    portions: parseInt(r.querySelector('.item-portions').value, 10),
    hoursUntilDeadline: parseInt(r.querySelector('.item-hours').value, 10),
    chilled: r.querySelector('.item-chilled').checked
  }));
  try {
    const res = await api('/api/donations', 'POST', { donorId, items });
    closeModal('modal-donation');
    applyResponseState(res);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

// ------------------------------------------------------------------ Helpers

function urgencyBadge(u) {
  if (u === 'KRITIS') return '<span class="badge badge-rose">🔥 KRITIS</span>';
  if (u === 'SEDANG') return '<span class="badge badge-amber">⏱ SEDANG</span>';
  if (u === 'RENDAH') return '<span class="badge badge-emerald">✓ RENDAH</span>';
  return '<span class="badge badge-slate">TIDAK LAYAK</span>';
}

function statusBadge(code, label) {
  if (code === 'DELIVERED') return `<span class="badge badge-emerald">✓ ${esc(label)}</span>`;
  if (code === 'PLANNED') return `<span class="badge badge-amber">📦 ${esc(label)}</span>`;
  return `<span class="badge badge-slate">✕ ${esc(label)}</span>`;
}

function formatMinutes(mins) {
  if (mins <= 0) return 'Kedaluwarsa';
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  return h > 0 ? `${h} jam ${m} mnt` : `${m} menit`;
}

function showToast(msg, type = 'success') {
  const container = document.getElementById('toast-container');
  const el = document.createElement('div');
  el.className = 'toast ' + type;
  el.textContent = msg;
  container.appendChild(el);
  setTimeout(() => el.remove(), 4000);
}

function esc(s) {
  return String(s == null ? '' : s)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}
