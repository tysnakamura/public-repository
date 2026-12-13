'use strict';

/* =====================================================
 * 定数
 * ===================================================== */
const STORAGE_KEY = 'taskBoard.v1';
const STATUSES = ['todo', 'doing', 'done'];
const PRIORITIES = { high: '高', medium: '中', low: '低' };
const TITLE_MAX = 50;
const DESC_MAX = 500;

/* =====================================================
 * 状態（アプリのデータはこの配列だけ）
 * ===================================================== */
let cards = load();

// ダイアログの状態: 編集中のカードid（追加時は null）と、追加先の列
let editingId = null;
let addingStatus = 'todo';

// ドラッグ中のカードid
let draggingId = null;

/* =====================================================
 * 保存・読み込み（F-09, F-10）
 * ===================================================== */
function load() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return [];
    const data = JSON.parse(raw);
    if (!Array.isArray(data)) return [];
    // 最低限の形をしているものだけ残す（壊れたデータ対策）
    return data.filter(c =>
      c && typeof c.id === 'string' && typeof c.title === 'string' &&
      STATUSES.includes(c.status) && c.priority in PRIORITIES
    );
  } catch (e) {
    return [];
  }
}

function save() {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(cards));
  } catch (e) {
    alert('保存に失敗しました。ブラウザの設定を確認してください。');
  }
}

/* =====================================================
 * データ操作
 * ===================================================== */
// 指定した列のカードを order 順に返す
function cardsOf(status) {
  return cards
    .filter(c => c.status === status)
    .sort((a, b) => a.order - b.order);
}

// 列内の order を 0,1,2... に振り直す
function renumber(status) {
  cardsOf(status).forEach((c, i) => { c.order = i; });
}

// 入力チェック（N-06）。問題なければ null、あればエラー文を返す
function validate(data) {
  const title = data.title.trim();
  if (title === '') return 'タイトルを入力してください。';
  if (title.length > TITLE_MAX) return `タイトルは${TITLE_MAX}文字以内にしてください。`;
  if (data.description.length > DESC_MAX) return `説明文は${DESC_MAX}文字以内にしてください。`;
  return null;
}

// F-02: 列の末尾に追加
function addCard(data, status) {
  cards.push({
    id: 'c_' + Date.now() + '_' + Math.floor(Math.random() * 1000),
    title: data.title.trim(),
    description: data.description,
    priority: data.priority,
    dueDate: data.dueDate,
    status: status,
    order: cardsOf(status).length,
    createdAt: new Date().toISOString()
  });
  commit();
}

// F-03
function updateCard(id, data) {
  const card = cards.find(c => c.id === id);
  if (!card) return;
  card.title = data.title.trim();
  card.description = data.description;
  card.priority = data.priority;
  card.dueDate = data.dueDate;
  commit();
}

// F-04
function deleteCard(id) {
  const card = cards.find(c => c.id === id);
  if (!card) return;
  cards = cards.filter(c => c.id !== id);
  renumber(card.status);
  commit();
}

// F-05, F-06: 列間の移動と同じ列内の並び替えを1つの関数で行う
// toIndex は「移動するカード自身を除いた、移動先の列」での挿入位置
function moveCard(id, toStatus, toIndex) {
  const card = cards.find(c => c.id === id);
  if (!card) return;
  const fromStatus = card.status;

  const target = cardsOf(toStatus).filter(c => c.id !== id);
  target.splice(toIndex, 0, card);
  card.status = toStatus;
  target.forEach((c, i) => { c.order = i; });

  if (fromStatus !== toStatus) renumber(fromStatus);
  commit();
}

// 変更のたびに「保存 → 再描画」
function commit() {
  save();
  render();
}

/* =====================================================
 * 期限（F-08）
 * ===================================================== */
// 今日の日付を YYYY-MM-DD で返す（ローカル時間）
function todayString() {
  const d = new Date();
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  return `${d.getFullYear()}-${mm}-${dd}`;
}

// 期限が今日より前で、Done 以外なら期限切れ
function isOverdue(card) {
  return Boolean(card.dueDate) && card.status !== 'done' && card.dueDate < todayString();
}

/* =====================================================
 * 描画（F-01, F-07, F-08）
 * ===================================================== */
function render() {
  STATUSES.forEach(status => {
    const container = document.querySelector(`.cards[data-status="${status}"]`);
    container.replaceChildren();
    const list = cardsOf(status);
    list.forEach(card => container.appendChild(createCardElement(card)));
    container.closest('.column').querySelector('.count').textContent = list.length;
  });
}

function createCardElement(card) {
  const el = document.createElement('article');
  el.className = `card p-${card.priority}`;
  el.dataset.id = card.id;
  el.draggable = true;
  el.tabIndex = 0;

  // ユーザー入力は textContent で入れる（HTMLとして解釈させない）
  const title = document.createElement('p');
  title.className = 'card-title';
  title.textContent = card.title;
  el.appendChild(title);

  if (card.description) {
    const desc = document.createElement('p');
    desc.className = 'card-desc';
    desc.textContent = card.description;
    el.appendChild(desc);
  }

  const meta = document.createElement('div');
  meta.className = 'card-meta';

  const badge = document.createElement('span');
  badge.className = `badge ${card.priority}`;
  badge.textContent = `優先度 ${PRIORITIES[card.priority]}`;
  meta.appendChild(badge);

  if (card.dueDate) {
    const due = document.createElement('span');
    const overdue = isOverdue(card);
    due.className = 'due' + (overdue ? ' overdue' : '');
    due.textContent = `期限 ${card.dueDate}` + (overdue ? '（期限切れ）' : '');
    meta.appendChild(due);
  }
  el.appendChild(meta);

  return el;
}

/* =====================================================
 * ダイアログ（追加・編集）
 * ===================================================== */
const dialog = document.getElementById('card-dialog');
const form = document.getElementById('card-form');
const errorEl = document.getElementById('form-error');
const deleteBtn = document.getElementById('delete-btn');

function showError(message) {
  errorEl.textContent = message || '';
  errorEl.hidden = !message;
}

function openAddDialog(status) {
  editingId = null;
  addingStatus = status;
  form.reset();
  document.getElementById('f-priority').value = 'medium';
  document.getElementById('dialog-title').textContent = 'カードを追加';
  deleteBtn.hidden = true;
  showError('');
  dialog.showModal();
  document.getElementById('f-title').focus();
}

function openEditDialog(id) {
  const card = cards.find(c => c.id === id);
  if (!card) return;
  editingId = id;
  form.reset();
  document.getElementById('f-title').value = card.title;
  document.getElementById('f-desc').value = card.description || '';
  document.getElementById('f-priority').value = card.priority;
  document.getElementById('f-due').value = card.dueDate || '';
  document.getElementById('dialog-title').textContent = 'カードを編集';
  deleteBtn.hidden = false;
  showError('');
  dialog.showModal();
  document.getElementById('f-title').focus();
}

form.addEventListener('submit', e => {
  e.preventDefault();
  const data = {
    title: document.getElementById('f-title').value,
    description: document.getElementById('f-desc').value,
    priority: document.getElementById('f-priority').value,
    dueDate: document.getElementById('f-due').value
  };
  const error = validate(data);
  if (error) {
    showError(error);
    return;
  }
  if (editingId) updateCard(editingId, data);
  else addCard(data, addingStatus);
  dialog.close();
});

document.getElementById('cancel-btn').addEventListener('click', () => dialog.close());

deleteBtn.addEventListener('click', () => {
  if (!editingId) return;
  if (confirm('このカードを削除します。よろしいですか？')) {
    deleteCard(editingId);
    dialog.close();
  }
});

/* =====================================================
 * ボードのクリック操作
 * ===================================================== */
const board = document.getElementById('board');

board.addEventListener('click', e => {
  const addBtn = e.target.closest('.add-btn');
  if (addBtn) {
    openAddDialog(addBtn.dataset.status);
    return;
  }
  const cardEl = e.target.closest('.card');
  if (cardEl) openEditDialog(cardEl.dataset.id);
});

// キーボードでも開けるようにする（Enter）
board.addEventListener('keydown', e => {
  if (e.key === 'Enter' && e.target.classList.contains('card')) {
    openEditDialog(e.target.dataset.id);
  }
});

/* =====================================================
 * ドラッグ&ドロップ（F-05, F-06）
 * ===================================================== */
const dropLine = document.createElement('div');
dropLine.className = 'drop-line';

// カーソルのY座標から、列内の挿入位置を求める
// （ドラッグ中のカード自身は数えない）
function getDropIndex(container, clientY) {
  const others = [...container.querySelectorAll('.card:not(.dragging)')];
  let index = 0;
  for (const el of others) {
    const rect = el.getBoundingClientRect();
    if (clientY > rect.top + rect.height / 2) index++;
  }
  return index;
}

function clearDragMarks() {
  dropLine.remove();
  document.querySelectorAll('.drag-over').forEach(el => el.classList.remove('drag-over'));
}

board.addEventListener('dragstart', e => {
  const cardEl = e.target.closest('.card');
  if (!cardEl) return;
  draggingId = cardEl.dataset.id;
  e.dataTransfer.effectAllowed = 'move';
  e.dataTransfer.setData('text/plain', draggingId); // Firefox 対策
  // 見た目の変更はドラッグ画像が作られた後に行う
  setTimeout(() => cardEl.classList.add('dragging'), 0);
});

board.addEventListener('dragover', e => {
  const container = e.target.closest('.cards');
  if (!container || !draggingId) return;
  e.preventDefault(); // これがないと drop が発火しない
  e.dataTransfer.dropEffect = 'move';

  clearDragMarks();
  container.classList.add('drag-over');

  // 挿入位置に目印の線を表示
  const index = getDropIndex(container, e.clientY);
  const others = [...container.querySelectorAll('.card:not(.dragging)')];
  if (index < others.length) container.insertBefore(dropLine, others[index]);
  else container.appendChild(dropLine);
});

board.addEventListener('drop', e => {
  const container = e.target.closest('.cards');
  if (!container || !draggingId) return;
  e.preventDefault();
  const index = getDropIndex(container, e.clientY);
  const id = draggingId;
  draggingId = null;
  clearDragMarks();
  moveCard(id, container.dataset.status, index);
});

// ドロップ成功・キャンセルどちらでも最後に呼ばれる
board.addEventListener('dragend', () => {
  draggingId = null;
  clearDragMarks();
  document.querySelectorAll('.dragging').forEach(el => el.classList.remove('dragging'));
});

/* =====================================================
 * 起動
 * ===================================================== */
render();
