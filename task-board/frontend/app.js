'use strict';
// 状態管理・描画・カード・ボード・列の追加／変更／削除。更新後は必ずサーバーから取り直して描画する。

const PRIORITY_LABEL = { high: '高', medium: '中', low: '低' };
const PRIORITY_RANK = { high: 0, medium: 1, low: 2 };

// サーバーから取るデータは boards と currentBoard の2つ。ほかは表示だけの状態
let boards = [];        // ボード一覧 [{id, name}]
let currentBoard = null; // 選択中のボード（列・カードを含む）
let searchQuery = '';    // 検索語。表示だけの状態で、保存しない。空なら絞り込まない
const sortModes = new Map(); // 列ID → 表示順（priority / due）。未登録は手動。表示だけの状態で、保存しない
let drag = null;         // ドラッグ中のもの { type: 'card' | 'column', id }（表示だけの状態。カードと列を区別する）
let openMenuId = null;   // 開いている列メニューの列ID（表示だけの状態）
const MAX_COLUMNS = 8;

const $ = (s) => document.querySelector(s);

// 描画し直すと要素が作り直されるので、操作していた場所にフォーカスを戻す
function focusInColumn(columnId, selector) {
  const target = document.querySelector('.column[data-id="' + columnId + '"] ' + selector);
  if (target) target.focus();
}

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

function showError(message) {
  const bar = $('#error-bar');
  bar.textContent = message;
  bar.hidden = false;
}

function clearError() {
  const bar = $('#error-bar');
  bar.textContent = '';
  bar.hidden = true;
}

// ローカル日付の YYYY-MM-DD
function today() {
  const d = new Date();
  const p = (n) => String(n).padStart(2, '0');
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate());
}

// 描画の直前に並べ替える（元の配列と position は変えない）。同順位は position の順（API が position 順に返し、sort は安定）
const sortModeOf = (column) => sortModes.get(column.id) || 'manual';

function sortedCards(cards, sortMode) {
  const list = cards.slice();
  if (sortMode === 'priority') {
    list.sort((a, b) => (PRIORITY_RANK[a.priority] ?? 9) - (PRIORITY_RANK[b.priority] ?? 9));
  } else if (sortMode === 'due') {
    list.sort((a, b) => (a.dueDate || '9999-99-99').localeCompare(b.dueDate || '9999-99-99')); // 期限なしは最後
  }
  return list;
}

// カードの順序（position）を、見えている並びのまま指定できるか。並び替え中・検索中は、見えている並びが全体の並びと違う
function isManualOrder(column) {
  return sortModeOf(column) === 'manual' && !searchQuery;
}

// 列ごとの並び順の選択欄。見出し（列のドラッグ対象）の外に置く
function renderSortSelect(col) {
  const select = el('select', { 'aria-label': col.name + 'の並び順' }, [
    el('option', { value: 'manual', text: '手動' }),
    el('option', { value: 'priority', text: '優先度順（高→低）' }),
    el('option', { value: 'due', text: '期限順（近い順）' }),
  ]);
  select.value = sortModeOf(col);
  select.addEventListener('change', () => {
    sortModes.set(col.id, select.value);
    render();
    focusInColumn(col.id, '.column-sort select');
  });
  return el('label', { class: 'column-sort' }, [document.createTextNode('並び順'), select]);
}

function isOverdue(card, column) {
  return !column.isDone && card.dueDate != null && card.dueDate < today();
}

function render() {
  const sel = $('#board-select');
  sel.replaceChildren(...boards.map((b) => el('option', { value: b.id, text: b.name })));
  if (currentBoard) sel.value = currentBoard.id;
  sel.disabled = boards.length === 0;
  $('#board-rename').disabled = !currentBoard;
  $('#board-delete').disabled = !currentBoard || boards.length <= 1; // 最後の1つは削除できない

  renderSearchStatus();

  const main = $('#board');
  main.replaceChildren();
  if (boards.length === 0) {
    main.append(el('p', { class: 'empty', text: 'ボードがありません。' }));
  } else if (currentBoard) {
    if (currentBoard.columns.length === 0) main.append(el('p', { class: 'empty', text: '列がありません。' }));
    currentBoard.columns.forEach((col) => main.append(renderColumn(col)));
    const full = currentBoard.columns.length >= MAX_COLUMNS;
    const addCol = el('button', { type: 'button', class: 'add-column', text: '+ 列を追加',
      onclick: () => openColumnDialog() });
    addCol.disabled = full;
    if (full) addCol.title = '列は最大' + MAX_COLUMNS + '列までです';
    main.append(addCol);
  }
}

function renderSearchStatus() {
  const status = $('#search-status');
  $('#search-clear').hidden = !searchQuery;
  if (!searchQuery || !currentBoard) { status.hidden = true; return; }
  const n = currentBoard.columns.reduce((sum, c) => sum + c.cards.length, 0);
  status.textContent = '「' + searchQuery + '」の検索結果: ' + (n ? n + '件' : '該当するカードはありません');
  status.hidden = false;
}

function renderColumn(col) {
  const head = el('div', { class: 'column-head', draggable: 'true' }, [
    el('h2', {}, [
      document.createTextNode(col.name + ' '),
      el('span', { class: 'count', text: '(' + col.cards.length + ')' }),
      col.isDone ? el('span', { class: 'done-badge', text: '完了列' }) : null,
    ]),
    el('button', { type: 'button', class: 'menu-btn', 'aria-label': col.name + 'のメニュー', text: '⋮',
      'aria-expanded': String(openMenuId === col.id),
      onclick: (e) => {
        e.stopPropagation();
        openMenuId = openMenuId === col.id ? null : col.id;
        render();
        focusInColumn(col.id, '.menu-btn');
      } }),
    openMenuId === col.id
      ? el('div', { class: 'menu' }, [
          el('button', { type: 'button', text: '名前変更', onclick: () => { closeMenu(); openColumnDialog(col); } }),
          el('button', { type: 'button', text: '削除', onclick: () => deleteColumn(col) }),
        ])
      : null,
  ]);
  const cards = el('div', { class: 'cards' }, sortedCards(col.cards, sortModeOf(col)).map((c) => renderCard(c, col)));
  const add = el('button', { type: 'button', class: 'add-card', text: '+ カード追加',
    onclick: () => openCardDialog(col) });
  const section = el('section', { class: 'column', 'data-id': col.id }, [head, renderSortSelect(col), cards, add]);

  // 列見出しのドラッグ（列の並び替え）
  head.addEventListener('dragstart', (e) => {
    drag = { type: 'column', id: col.id };
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', String(col.id));
    setTimeout(() => section.classList.add('col-dragging'), 0);
  });
  head.addEventListener('dragend', endDrag);

  // ドロップ先。ドラッグ中は移動先の列を点線で強調する
  section.addEventListener('dragover', (e) => {
    if (!drag) return;
    if (drag.type === 'column' && drag.id === col.id) return; // 自分自身の上には置けない
    e.preventDefault();
    section.classList.add(drag.type === 'card' ? 'drop-target' : 'col-over');
  });
  section.addEventListener('dragleave', (e) => {
    if (!section.contains(e.relatedTarget)) section.classList.remove('drop-target', 'col-over');
  });
  section.addEventListener('drop', (e) => {
    if (!drag) return;
    e.preventDefault();
    section.classList.remove('drop-target', 'col-over');
    if (drag.type === 'card') dropCard(col, cards, e.clientY);
    else dropColumn(col, section, e.clientX);
  });
  return section;
}

function renderCard(card, col) {
  const overdue = isOverdue(card, col);
  const node = el('div', { class: 'card', 'data-id': card.id, tabindex: '0', role: 'button',
    draggable: 'true',
    onclick: () => openCardDialog(col, card),
    onkeydown: (e) => {
      if (e.key !== 'Enter' && e.key !== ' ') return; // role="button" は Enter と Space の両方で押せる
      e.preventDefault(); // Space でのスクロールと、開いたダイアログへのキー入力を防ぐ
      openCardDialog(col, card);
    } }, [
    el('div', { class: 'card-top' }, [
      el('span', { class: 'badge ' + card.priority, text: PRIORITY_LABEL[card.priority] || card.priority }),
      el('span', { class: 'card-title', text: card.title }),
    ]),
    card.dueDate
      ? el('div', { class: 'card-due' + (overdue ? ' overdue' : ''),
          text: '期限 ' + card.dueDate.slice(5).replace('-', '/') + (overdue ? '（期限切れ）' : '') })
      : null,
  ]);
  node.addEventListener('dragstart', (e) => {
    drag = { type: 'card', id: card.id };
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', String(card.id));
    setTimeout(() => node.classList.add('dragging'), 0); // すぐに付けるとドラッグ画像まで薄くなる
  });
  node.addEventListener('dragend', endDrag);
  return node;
}

function endDrag() {
  drag = null;
  document.querySelectorAll('.dragging, .drop-target, .col-dragging, .col-over')
    .forEach((n) => n.classList.remove('dragging', 'drop-target', 'col-dragging', 'col-over'));
}

// ---- 列の並び替え ----
// ドロップ先の列の左半分なら手前、右半分なら後ろに入れる
function dropColumn(toColumn, sectionEl, x) {
  const ids = currentBoard.columns.map((c) => c.id).filter((id) => id !== drag.id);
  const r = sectionEl.getBoundingClientRect();
  const at = ids.indexOf(toColumn.id) + (x < r.left + r.width / 2 ? 0 : 1);
  ids.splice(at, 0, drag.id);
  if (ids.every((id, i) => id === currentBoard.columns[i].id)) return; // 順番が変わらない
  runAction(() => api.reorderColumns(currentBoard.id, ids), reloadCurrent);
}

// ---- カードの移動・並び替え（HTML5 Drag and Drop） ----
// 挿入位置: カーソルのY座標が、各カードの中心より上にある最初のカードの手前（ドラッグ中のカード自身は数えない）
function dropIndex(cardsEl, y) {
  const nodes = [...cardsEl.querySelectorAll('.card:not(.dragging)')];
  const i = nodes.findIndex((n) => { const r = n.getBoundingClientRect(); return y < r.top + r.height / 2; });
  return i === -1 ? nodes.length : i;
}

function dropCard(toColumn, cardsEl, y) {
  const id = drag.id;
  const fromColumn = currentBoard.columns.find((c) => c.cards.some((k) => k.id === id));
  const sameColumn = fromColumn && fromColumn.id === toColumn.id;
  // 移動先の列が「手動」以外（または検索中）のときは、同じ列の中の入れ替えはしない。別の列へは、位置を指定せず末尾へ移す
  if (!isManualOrder(toColumn)) {
    if (sameColumn) return;
    runAction(() => api.moveCard(id, { columnId: toColumn.id }), reloadCurrent);
    return;
  }
  const index = dropIndex(cardsEl, y);
  // 同じ列で、位置が変わらないなら何もしない
  if (sameColumn && fromColumn.cards.findIndex((k) => k.id === id) === index) return;
  runAction(() => api.moveCard(id, { columnId: toColumn.id, index }), reloadCurrent);
}

let loadSeq = 0; // 古い応答で、新しい検索結果を上書きしないための連番
async function loadBoard(id) {
  const seq = ++loadSeq;
  try {
    const board = await api.getBoard(id, searchQuery);
    if (seq !== loadSeq) return;
    currentBoard = board;
    clearError();
  } catch (e) {
    if (seq !== loadSeq) return;
    showError(e.message); // 失敗時は画面の内容を変えない
  }
  render();
}

// ---- カードダイアログ（追加・編集） ----
let cardCtx = null; // { column, card }  card が null なら追加

function setFieldError(id, msg) { $('#' + id).textContent = msg || ''; }

function openCardDialog(column, card = null) {
  cardCtx = { column, card };
  $('#card-dialog-title').textContent = card ? 'カードを編集' : 'カードを追加';
  $('#c-title').value = card ? card.title : '';
  $('#c-desc').value = card ? card.description : '';
  $('#c-priority').value = card ? card.priority : 'medium';
  $('#c-due').value = card && card.dueDate ? card.dueDate : '';
  $('#c-delete').hidden = !card;
  ['c-title-err', 'c-desc-err', 'c-due-err', 'c-form-err'].forEach((i) => setFieldError(i, ''));
  $('#card-dialog').showModal();
  $('#c-title').focus();
}

// 画面側の検証（サーバーが最終判断。ここは利用者にすぐ知らせるため）
function validateCardForm(title, desc, due) {
  let ok = true;
  ['c-title-err', 'c-desc-err', 'c-due-err', 'c-form-err'].forEach((i) => setFieldError(i, ''));
  if (!title) { setFieldError('c-title-err', 'タイトルを入力してください'); ok = false; }
  else if (title.length > 50) { setFieldError('c-title-err', 'タイトルは50文字以内で入力してください'); ok = false; }
  if (desc.length > 500) { setFieldError('c-desc-err', '説明文は500文字以内で入力してください'); ok = false; }
  if (due && !/^\d{4}-\d{2}-\d{2}$/.test(due)) { setFieldError('c-due-err', '期限の日付が正しくありません'); ok = false; }
  return ok;
}

// 操作の失敗を表示する。404 / 409 は画面の内容が古いので、先に取り直す（取り直すとエラー表示が消えるため、順番が大事）。
// 通信エラーなどでは、画面の内容を変えない
async function showActionError(e) {
  if (e.status === 404 || e.status === 409) await reloadBoards(currentBoard && currentBoard.id);
  showError(e.message);
}

// ダイアログの保存処理。400 はダイアログ内に表示、それ以外はダイアログを閉じてエラーバーに表示。
// 成功したらダイアログを閉じ、afterSave（再取得して描画）を実行する。
async function submitDialog(dialogId, errId, action, afterSave) {
  const dialog = $('#' + dialogId);
  const buttons = dialog.querySelectorAll('button');
  buttons.forEach((b) => { b.disabled = true; });
  let result;
  try {
    result = await action();
  } catch (e) {
    buttons.forEach((b) => { b.disabled = false; });
    if (e.status === 400) { setFieldError(errId, e.message); return; }
    dialog.close();
    await showActionError(e);
    return;
  }
  buttons.forEach((b) => { b.disabled = false; });
  dialog.close();
  await afterSave(result);
}

// ダイアログを使わない操作（削除など）。失敗はエラーバーに表示する。
async function runAction(action, afterSave) {
  let result;
  try {
    result = await action();
  } catch (e) {
    await showActionError(e);
    return;
  }
  await afterSave(result);
}

const reloadCurrent = () => loadBoard(currentBoard.id);

$('#card-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const title = $('#c-title').value.trim();
  const description = $('#c-desc').value;
  const dueDate = $('#c-due').value;
  if (!validateCardForm(title, description, dueDate)) return;
  const body = { title, description, priority: $('#c-priority').value, dueDate: dueDate || null };
  const { column, card } = cardCtx;
  submitDialog('card-dialog', 'c-form-err',
    () => (card ? api.updateCard(card.id, body) : api.createCard(column.id, body)), reloadCurrent);
});

$('#c-delete').addEventListener('click', () => {
  if (!confirm('このカードを削除します。よろしいですか？')) return; // 取り消すとダイアログに戻る
  submitDialog('card-dialog', 'c-form-err', () => api.deleteCard(cardCtx.card.id), reloadCurrent);
});

$('#c-cancel').addEventListener('click', () => $('#card-dialog').close());

// ---- 検索（タイトル・説明文。結果はボード画面にそのまま表示する） ----
let searchTimer = null;

function applySearch() {
  clearTimeout(searchTimer);
  const q = $('#search-input').value.trim();
  if (q === searchQuery) return;
  searchQuery = q;
  if (currentBoard) loadBoard(currentBoard.id);
  else render();
}

function scheduleSearch() {
  clearTimeout(searchTimer);
  searchTimer = setTimeout(applySearch, 150); // 入力が止まったら検索する（N-02: 操作から反映まで0.3秒以内）
}

// 日本語入力の変換中は検索せず、確定してから検索する
$('#search-input').addEventListener('input', (e) => {
  if (e.isComposing) clearTimeout(searchTimer);
  else scheduleSearch();
});
$('#search-input').addEventListener('compositionend', scheduleSearch);
$('#search-form').addEventListener('submit', (e) => { e.preventDefault(); applySearch(); });
$('#search-clear').addEventListener('click', () => {
  $('#search-input').value = '';
  applySearch();
  $('#search-input').focus();
});

// ---- ボード（作成・名前変更・削除） ----
let boardCtx = null; // null なら作成、ボードなら名前変更

// ボード一覧を取り直し、selectId のボード（なければ先頭）を表示する
async function reloadBoards(selectId) {
  try {
    boards = await api.getBoards();
  } catch (e) {
    showError(e.message);
    render();
    return;
  }
  const target = boards.find((b) => b.id === selectId) || boards[0];
  if (target) await loadBoard(target.id);
  else { currentBoard = null; render(); }
}

function openBoardDialog(board = null) {
  boardCtx = board;
  $('#board-dialog-title').textContent = board ? 'ボード名を変更' : 'ボードを作成';
  $('#b-name').value = board ? board.name : '';
  ['b-name-err', 'b-form-err'].forEach((i) => setFieldError(i, ''));
  $('#board-dialog').showModal();
  $('#b-name').focus();
}

$('#board-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const name = $('#b-name').value.trim();
  setFieldError('b-name-err', ''); setFieldError('b-form-err', '');
  if (!name) return setFieldError('b-name-err', 'ボード名を入力してください');
  if (name.length > 30) return setFieldError('b-name-err', 'ボード名は30文字以内で入力してください');
  if (boardCtx) {
    const id = boardCtx.id;
    submitDialog('board-dialog', 'b-form-err', () => api.renameBoard(id, name), () => reloadBoards(id));
  } else {
    submitDialog('board-dialog', 'b-form-err', () => api.createBoard(name), (created) => reloadBoards(created.id));
  }
});

$('#b-cancel').addEventListener('click', () => $('#board-dialog').close());
$('#board-new').addEventListener('click', () => openBoardDialog());
$('#board-rename').addEventListener('click', () => openBoardDialog(currentBoard));
$('#board-delete').addEventListener('click', () => {
  if (!confirm('ボード「' + currentBoard.name + '」を、列とカードごと削除します。よろしいですか？')) return;
  runAction(() => api.deleteBoard(currentBoard.id), () => reloadBoards(null));
});

// ---- 列（追加・名前変更・削除） ----
let columnCtx = null; // null なら追加、列なら変更

function openColumnDialog(column = null) {
  columnCtx = column;
  $('#column-dialog-title').textContent = column ? '列を変更' : '列を追加';
  $('#l-name').value = column ? column.name : '';
  $('#l-done').checked = column ? column.isDone : false;
  ['l-name-err', 'l-form-err'].forEach((i) => setFieldError(i, ''));
  $('#column-dialog').showModal();
  $('#l-name').focus();
}

$('#column-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const name = $('#l-name').value.trim();
  setFieldError('l-name-err', ''); setFieldError('l-form-err', '');
  if (!name) return setFieldError('l-name-err', '列名を入力してください');
  if (name.length > 20) return setFieldError('l-name-err', '列名は20文字以内で入力してください');
  const body = { name, isDone: $('#l-done').checked };
  submitDialog('column-dialog', 'l-form-err',
    () => (columnCtx ? api.updateColumn(columnCtx.id, body) : api.createColumn(currentBoard.id, body)), reloadCurrent);
});

$('#l-cancel').addEventListener('click', () => $('#column-dialog').close());

function deleteColumn(col) {
  openMenuId = null;
  if (!confirm('列「' + col.name + '」を削除します。よろしいですか？')) return render();
  runAction(() => api.deleteColumn(col.id), reloadCurrent);
}

// 開いている列メニューを閉じて、開いたボタンにフォーカスを戻す
function closeMenu() {
  const id = openMenuId;
  if (id === null) return;
  openMenuId = null;
  render();
  focusInColumn(id, '.menu-btn');
}

// 列メニューは、外側のクリックか Esc キーで閉じる
document.addEventListener('click', () => { if (openMenuId !== null) { openMenuId = null; render(); } });
document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeMenu(); });

async function init() {
  try {
    boards = await api.getBoards();
  } catch (e) {
    showError(e.message);
    render();
    return;
  }
  if (boards.length > 0) await loadBoard(boards[0].id);
  else render();
}

$('#board-select').addEventListener('change', (e) => loadBoard(e.target.value));
init();
