'use strict';
// 状態管理・描画。表示（読み取り）のみ。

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
  return el('section', { class: 'column', 'data-id': col.id }, [head, cards]);
}

function renderCard(card, col) {
  const overdue = isOverdue(card, col);
  return el('div', { class: 'card', 'data-id': card.id }, [
    el('div', { class: 'card-top' }, [
      el('span', { class: 'badge ' + card.priority, text: PRIORITY_LABEL[card.priority] || card.priority }),
      el('span', { class: 'card-title', text: card.title }),
    ]),
    card.dueDate
      ? el('div', { class: 'card-due' + (overdue ? ' overdue' : ''),
          text: '期限 ' + card.dueDate.slice(5).replace('-', '/') + (overdue ? '（期限切れ）' : '') })
      : null,
  ]);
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
