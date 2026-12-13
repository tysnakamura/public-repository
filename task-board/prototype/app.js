'use strict';
// 画面確認用モック。データはメモリ上のみ（永続化なし）。

const MAX_COLUMNS = 8;
const PRIORITY_LABEL = { high: '高', mid: '中', low: '低' };

// ---- サンプルデータ ----
function isoOffset(days) {
  const d = new Date();
  d.setDate(d.getDate() + days);
  return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0');
}
let seq = 100;
const uid = () => 'id' + (++seq);

const state = {
  boards: [
    {
      id: 'b1', name: 'マイボード',
      columns: [
        { id: 'c1', name: 'To Do', done: false, cards: [
          { id: 'k1', title: '設計書をレビューする', desc: '画面設計と API 設計を確認', priority: 'high', due: isoOffset(7) },
          { id: 'k2', title: '買い物リストを作る', desc: '', priority: 'low', due: '' },
          { id: 'k3', title: '請求書を送る（期限切れの例）', desc: '', priority: 'high', due: isoOffset(-3) },
        ] },
        { id: 'c2', name: 'Doing', done: false, cards: [
          { id: 'k4', title: 'プロトタイプを作る', desc: 'HTML / CSS / JS のみ', priority: 'mid', due: isoOffset(2) },
        ] },
        { id: 'c3', name: 'Done', done: true, cards: [
          { id: 'k5', title: '要件定義書を書く', desc: '', priority: 'mid', due: isoOffset(-10) },
        ] },
      ],
    },
    {
      id: 'b2', name: '勉強計画',
      columns: [
        { id: 'c4', name: '未着手', done: false, cards: [
          { id: 'k6', title: 'SQL の基礎を学ぶ', desc: '', priority: 'mid', due: isoOffset(14) },
        ] },
        { id: 'c5', name: '完了', done: true, cards: [] },
      ],
    },
  ],
  currentId: 'b1',
  sort: 'manual', // manual | priority | due
};

const PRIORITY_RANK = { high: 0, mid: 1, low: 2 };
// 表示用の並び替え。元の配列（手動順）は変えない。同順位は手動順を保つ（sort は安定）
function sortedCards(cards) {
  const list = cards.slice();
  if (state.sort === 'priority') list.sort((a, b) => PRIORITY_RANK[a.priority] - PRIORITY_RANK[b.priority]);
  else if (state.sort === 'due') list.sort((a, b) => (a.due || '9999-99-99').localeCompare(b.due || '9999-99-99'));
  return list;
}

const $ = (s) => document.querySelector(s);
const board = () => state.boards.find((b) => b.id === state.currentId);

function el(tag, props = {}, children = []) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(props)) {
    if (k === 'class') e.className = v;
    else if (k === 'text') e.textContent = v;
    else if (k.startsWith('on')) e.addEventListener(k.slice(2), v);
    else e.setAttribute(k, v);
  }
  [].concat(children).forEach((c) => c && e.append(c));
  return e;
}

// ---- 描画 ----
let openMenuId = null;
let drag = null; // { type: 'card'|'column', id }

function render() {
  // ヘッダー
  const sel = $('#board-select');
  sel.replaceChildren(...state.boards.map((b) => el('option', { value: b.id, text: b.name })));
  sel.value = state.currentId;
  $('#sort-select').value = state.sort;
  $('#board-delete').disabled = state.boards.length <= 1;

  const main = $('#board');
  main.replaceChildren();
  const b = board();
  if (!b.columns.length) main.append(el('p', { class: 'empty', text: '列がありません。「+ 列を追加」から作成してください。' }));
  b.columns.forEach((col) => main.append(renderColumn(col)));

  const addCol = el('button', { type: 'button', class: 'add-column', text: '+ 列を追加', onclick: () => openColumnDialog() });
  addCol.disabled = b.columns.length >= MAX_COLUMNS;
  if (addCol.disabled) addCol.title = '列は最大' + MAX_COLUMNS + '列までです';
  main.append(addCol);
}

function renderColumn(col) {
  const menu = openMenuId === col.id
    ? el('div', { class: 'menu' }, [
        el('button', { type: 'button', text: '名前変更', onclick: () => { openMenuId = null; openColumnDialog(col); } }),
        el('button', { type: 'button', text: '削除', onclick: () => deleteColumn(col) }),
      ])
    : null;

  const head = el('div', { class: 'column-head', draggable: 'true' }, [
    el('h2', {}, [
      document.createTextNode(col.name + ' '),
      el('span', { class: 'count', text: '(' + col.cards.length + ')' }),
      col.done ? el('span', { class: 'done-badge', text: '完了列' }) : null,
    ]),
    el('button', { type: 'button', class: 'menu-btn', 'aria-label': col.name + 'のメニュー', text: '⋮',
      onclick: (e) => { e.stopPropagation(); openMenuId = openMenuId === col.id ? null : col.id; render(); } }),
    menu,
  ]);

  const cards = el('div', { class: 'cards' }, sortedCards(col.cards).map((c) => renderCard(c, col)));
  const section = el('section', { class: 'column', 'data-id': col.id }, [
    head, cards,
    el('button', { type: 'button', class: 'add-card', text: '+ カード追加', onclick: () => openCardDialog(col.id) }),
  ]);

  // 列のドラッグ（並べ替え）
  head.addEventListener('dragstart', (e) => {
    drag = { type: 'column', id: col.id };
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', col.id);
    setTimeout(() => section.classList.add('col-dragging'), 0);
  });
  head.addEventListener('dragend', endDrag);

  // ドロップ先
  section.addEventListener('dragover', (e) => {
    if (!drag) return;
    e.preventDefault();
    if (drag.type === 'card') {
      section.classList.add('drop-target');
      placeGhost(cards, e.clientY);
    } else if (drag.id !== col.id) {
      section.classList.add('col-over');
    }
  });
  section.addEventListener('dragleave', (e) => {
    if (!section.contains(e.relatedTarget)) section.classList.remove('drop-target', 'col-over');
  });
  section.addEventListener('drop', (e) => {
    if (!drag) return;
    e.preventDefault();
    if (drag.type === 'card') dropCard(col, cards, e.clientY);
    else dropColumn(col);
    endDrag();
  });
  return section;
}

function renderCard(card, col) {
  const overdue = !col.done && card.due && card.due < isoOffset(0);
  const node = el('div', { class: 'card', draggable: 'true', 'data-id': card.id, tabindex: '0',
    onclick: () => openCardDialog(col.id, card) }, [
    el('div', { class: 'card-top' }, [
      el('span', { class: 'badge ' + card.priority, text: PRIORITY_LABEL[card.priority] }),
      el('span', { class: 'card-title', text: card.title }),
    ]),
    card.due ? el('div', { class: 'card-due' + (overdue ? ' overdue' : ''),
      text: '期限 ' + card.due.slice(5).replace('-', '/') + (overdue ? '（期限切れ）' : '') }) : null,
  ]);
  node.addEventListener('keydown', (e) => { if (e.key === 'Enter') openCardDialog(col.id, card); });
  node.addEventListener('dragstart', (e) => {
    e.stopPropagation();
    drag = { type: 'card', id: card.id };
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', card.id);
    setTimeout(() => node.classList.add('dragging'), 0);
  });
  node.addEventListener('dragend', endDrag);
  return node;
}

// ---- ドラッグ&ドロップ ----
// 挿入位置: マウスのY座標が、各カードの中央より上にある最初のカードの手前
function dropIndex(cardsEl, y) {
  const nodes = [...cardsEl.querySelectorAll('.card:not(.dragging)')];
  const i = nodes.findIndex((n) => { const r = n.getBoundingClientRect(); return y < r.top + r.height / 2; });
  return i === -1 ? nodes.length : i;
}
function placeGhost() { /* 移動先の列を点線で強調するだけ（挿入線は省略） */ }

function dropCard(toCol, cardsEl, y) {
  const b = board();
  let moved = null;
  b.columns.forEach((c) => {
    const i = c.cards.findIndex((k) => k.id === drag.id);
    if (i >= 0) moved = c.cards.splice(i, 1)[0];
  });
  if (!moved) return;
  // 並び順が手動のときだけ位置を指定できる。自動ソート中は末尾に追加（表示は並び順に従う）
  if (state.sort === 'manual') toCol.cards.splice(dropIndex(cardsEl, y), 0, moved);
  else toCol.cards.push(moved);
}
function dropColumn(toCol) {
  const cols = board().columns;
  const from = cols.findIndex((c) => c.id === drag.id);
  const to = cols.findIndex((c) => c.id === toCol.id);
  if (from < 0 || from === to) return;
  cols.splice(to, 0, cols.splice(from, 1)[0]);
}
function endDrag() { drag = null; render(); }

// ---- ダイアログ共通 ----
function setError(id, msg) { $('#' + id).textContent = msg || ''; }
document.querySelectorAll('[data-close]').forEach((b) => b.addEventListener('click', () => b.closest('dialog').close()));

// カード
let cardCtx = null; // { colId, card|null }
function openCardDialog(colId, card = null) {
  openMenuId = null;
  cardCtx = { colId, card };
  $('#card-dialog-title').textContent = card ? 'カードを編集' : 'カードを追加';
  $('#c-title').value = card ? card.title : '';
  $('#c-desc').value = card ? card.desc : '';
  $('#c-priority').value = card ? card.priority : 'mid';
  $('#c-due').value = card ? card.due : '';
  $('#c-delete').style.display = card ? '' : 'none';
  ['c-title-err', 'c-desc-err', 'c-due-err'].forEach((i) => setError(i, ''));
  $('#card-dialog').showModal();
  $('#c-title').focus();
}
$('#card-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const title = $('#c-title').value.trim();
  const desc = $('#c-desc').value;
  const due = $('#c-due').value;
  let ok = true;
  setError('c-title-err', ''); setError('c-desc-err', ''); setError('c-due-err', '');
  if (!title) { setError('c-title-err', 'タイトルを入力してください。'); ok = false; }
  else if (title.length > 50) { setError('c-title-err', 'タイトルは50文字以内で入力してください。'); ok = false; }
  if (desc.length > 500) { setError('c-desc-err', '説明文は500文字以内で入力してください。'); ok = false; }
  if (due && !/^\d{4}-\d{2}-\d{2}$/.test(due)) { setError('c-due-err', '期限の日付が正しくありません。'); ok = false; }
  if (!ok) return;
  const data = { title, desc, priority: $('#c-priority').value, due };
  if (cardCtx.card) Object.assign(cardCtx.card, data);
  else board().columns.find((c) => c.id === cardCtx.colId).cards.push({ id: uid(), ...data });
  $('#card-dialog').close();
  render();
});
$('#c-delete').addEventListener('click', () => {
  if (!confirm('このカードを削除します。よろしいですか？')) return; // 取り消し → カードダイアログに戻る
  const col = board().columns.find((c) => c.id === cardCtx.colId);
  col.cards = col.cards.filter((k) => k.id !== cardCtx.card.id);
  $('#card-dialog').close();
  render();
});

// ボード
let boardCtx = null; // null=作成 / board=名前変更
function openBoardDialog(b = null) {
  boardCtx = b;
  $('#board-dialog-title').textContent = b ? 'ボード名を変更' : 'ボードを作成';
  $('#b-name').value = b ? b.name : '';
  setError('b-name-err', '');
  $('#board-dialog').showModal();
  $('#b-name').focus();
}
$('#board-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const name = $('#b-name').value.trim();
  if (!name) return setError('b-name-err', 'ボード名を入力してください。');
  if (name.length > 30) return setError('b-name-err', 'ボード名は30文字以内で入力してください。');
  if (boardCtx) boardCtx.name = name;
  else {
    const nb = { id: uid(), name, columns: [
      { id: uid(), name: 'To Do', done: false, cards: [] },
      { id: uid(), name: 'Doing', done: false, cards: [] },
      { id: uid(), name: 'Done', done: true, cards: [] },
    ] };
    state.boards.push(nb);
    state.currentId = nb.id;
  }
  $('#board-dialog').close();
  render();
});
$('#board-new').addEventListener('click', () => openBoardDialog());
$('#board-rename').addEventListener('click', () => openBoardDialog(board()));
$('#board-delete').addEventListener('click', () => {
  if (!confirm('ボード「' + board().name + '」を、列とカードごと削除します。よろしいですか？')) return;
  state.boards = state.boards.filter((b) => b.id !== state.currentId);
  state.currentId = state.boards[0].id;
  render();
});
$('#board-select').addEventListener('change', (e) => { state.currentId = e.target.value; openMenuId = null; render(); });

// 列
let colCtx = null;
function openColumnDialog(col = null) {
  colCtx = col;
  $('#column-dialog-title').textContent = col ? '列名を変更' : '列を追加';
  $('#l-name').value = col ? col.name : '';
  $('#l-done').checked = col ? col.done : false;
  setError('l-name-err', '');
  $('#column-dialog').showModal();
  $('#l-name').focus();
}
$('#column-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const name = $('#l-name').value.trim();
  if (!name) return setError('l-name-err', '列名を入力してください。');
  if (name.length > 20) return setError('l-name-err', '列名は20文字以内で入力してください。');
  const done = $('#l-done').checked;
  if (colCtx) Object.assign(colCtx, { name, done });
  else board().columns.push({ id: uid(), name, done, cards: [] });
  $('#column-dialog').close();
  render();
});
function deleteColumn(col) {
  openMenuId = null;
  const n = col.cards.length;
  if (!confirm('列「' + col.name + '」を削除します。' + (n ? '中の' + n + '件のカードも削除されます。' : '') + 'よろしいですか？')) return render();
  board().columns = board().columns.filter((c) => c.id !== col.id);
  render();
}

$('#sort-select').addEventListener('change', (e) => { state.sort = e.target.value; render(); });

// メニューを外側クリックで閉じる
document.addEventListener('click', () => { if (openMenuId) { openMenuId = null; render(); } });

render();
