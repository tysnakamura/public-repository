'use strict';
/* exported api */
// サーバーとの通信（fetch のラッパー）。失敗はすべて Error として投げる。

async function request(path, method = 'GET', body) {
  let res;
  try {
    const init = { method, headers: { Accept: 'application/json' } };
    if (body !== undefined) {
      init.headers['Content-Type'] = 'application/json';
      init.body = JSON.stringify(body);
    }
    res = await fetch(path, init);
  } catch {
    throw new Error('サーバーに接続できませんでした');
  }
  if (!res.ok) {
    let message = 'サーバーでエラーが発生しました（' + res.status + '）';
    try {
      const body = await res.json();
      if (body && body.error) message = body.error;
    } catch { /* 本文がJSONでなければ既定のメッセージを使う */ }
    const err = new Error(message);
    err.status = res.status; // 400 はダイアログ内、それ以外はエラーバーに出し分ける
    throw err;
  }
  return res.status === 204 ? null : res.json();
}

const api = {
  getBoards: () => request('/api/boards'),
  getBoard: (id, q) => request('/api/boards/' + encodeURIComponent(id) + (q ? '?q=' + encodeURIComponent(q) : '')),
  createBoard: (name) => request('/api/boards', 'POST', { name }),
  renameBoard: (id, name) => request('/api/boards/' + encodeURIComponent(id), 'PATCH', { name }),
  deleteBoard: (id) => request('/api/boards/' + encodeURIComponent(id), 'DELETE'),
  createColumn: (boardId, column) => request('/api/boards/' + encodeURIComponent(boardId) + '/columns', 'POST', column),
  reorderColumns: (boardId, columnIds) => request('/api/boards/' + encodeURIComponent(boardId) + '/columns/order', 'PUT', { columnIds }),
  updateColumn: (id, column) => request('/api/columns/' + encodeURIComponent(id), 'PATCH', column),
  deleteColumn: (id) => request('/api/columns/' + encodeURIComponent(id), 'DELETE'),
  createCard: (columnId, card) => request('/api/columns/' + encodeURIComponent(columnId) + '/cards', 'POST', card),
  updateCard: (id, card) => request('/api/cards/' + encodeURIComponent(id), 'PATCH', card),
  moveCard: (id, target) => request('/api/cards/' + encodeURIComponent(id) + '/move', 'POST', target),
  deleteCard: (id) => request('/api/cards/' + encodeURIComponent(id), 'DELETE'),
};
