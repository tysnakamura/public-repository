'use strict';
// 状態管理・描画・カードの追加／編集／削除。更新後は必ずサーバーから取り直して描画する。

const PRIORITY_LABEL = { high: '高', medium: '中', low: '低' };

// 保持する状態は2つだけ
let boards = [];        // ボード一覧 [{id, name}]
let currentBoard = null; // 選択中のボード（列・カードを含む）

const $ = (s) => document.querySelector(s);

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

function isOverdue(card, column) {
  return !column.isDone && card.dueDate != null && card.dueDate < today();
}

function render() {
  const sel = $('#board-select');
  sel.replaceChildren(...boards.map((b) => el('option', { value: b.id, text: b.name })));
  if (currentBoard) sel.value = currentBoard.id;
  sel.disabled = boards.length === 0;

  const main = $('#board');
  main.replaceChildren();
  if (boards.length === 0) {
    main.append(el('p', { class: 'empty', text: 'ボードがありません。' }));
  } else if (currentBoard) {
    if (currentBoard.columns.length === 0) main.append(el('p', { class: 'empty', text: '列がありません。' }));
    currentBoard.columns.forEach((col) => main.append(renderColumn(col)));
  }
}

function renderColumn(col) {
  const head = el('div', { class: 'column-head' }, [
    el('h2', {}, [
      document.createTextNode(col.name + ' '),
      el('span', { class: 'count', text: '(' + col.cards.length + ')' }),
      col.isDone ? el('span', { class: 'done-badge', text: '完了列' }) : null,
    ]),
  ]);
  const cards = el('div', { class: 'cards' }, col.cards.map((c) => renderCard(c, col)));
  const add = el('button', { type: 'button', class: 'add-card', text: '+ カード追加',
    onclick: () => openCardDialog(col) });
  return el('section', { class: 'column', 'data-id': col.id }, [head, cards, add]);
}

function renderCard(card, col) {
  const overdue = isOverdue(card, col);
  const node = el('div', { class: 'card', 'data-id': card.id, tabindex: '0', role: 'button',
    onclick: () => openCardDialog(col, card),
    onkeydown: (e) => { if (e.key === 'Enter') openCardDialog(col, card); } }, [
    el('div', { class: 'card-top' }, [
      el('span', { class: 'badge ' + card.priority, text: PRIORITY_LABEL[card.priority] || card.priority }),
      el('span', { class: 'card-title', text: card.title }),
    ]),
    card.dueDate
      ? el('div', { class: 'card-due' + (overdue ? ' overdue' : ''),
          text: '期限 ' + card.dueDate.slice(5).replace('-', '/') + (overdue ? '（期限切れ）' : '') })
      : null,
  ]);
  return node;
}

async function loadBoard(id) {
  try {
    currentBoard = await api.getBoard(id);
    clearError();
  } catch (e) {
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

// サーバー呼び出し。400 はダイアログ内に表示、それ以外はダイアログを閉じてエラーバーに表示。成功したら再取得して描画。
async function submitCard(action) {
  const buttons = document.querySelectorAll('#card-form button');
  buttons.forEach((b) => { b.disabled = true; });
  try {
    await action();
  } catch (e) {
    buttons.forEach((b) => { b.disabled = false; });
    if (e.status === 400) { setFieldError('c-form-err', e.message); return; }
    $('#card-dialog').close();
    showError(e.message);
    return;
  }
  buttons.forEach((b) => { b.disabled = false; });
  $('#card-dialog').close();
  await loadBoard(currentBoard.id);
}

$('#card-form').addEventListener('submit', (e) => {
  e.preventDefault();
  const title = $('#c-title').value.trim();
  const description = $('#c-desc').value;
  const dueDate = $('#c-due').value;
  if (!validateCardForm(title, description, dueDate)) return;
  const body = { title, description, priority: $('#c-priority').value, dueDate: dueDate || null };
  const { column, card } = cardCtx;
  submitCard(() => (card ? api.updateCard(card.id, body) : api.createCard(column.id, body)));
});

$('#c-delete').addEventListener('click', () => {
  if (!confirm('このカードを削除します。よろしいですか？')) return; // 取り消すとダイアログに戻る
  submitCard(() => api.deleteCard(cardCtx.card.id));
});

$('#c-cancel').addEventListener('click', () => $('#card-dialog').close());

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
