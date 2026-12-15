'use strict';
// サーバーとの通信（fetch のラッパー）。失敗はすべて Error として投げる。

async function request(path) {
  let res;
  try {
    res = await fetch(path, { headers: { Accept: 'application/json' } });
  } catch {
    throw new Error('サーバーに接続できませんでした');
  }
  if (!res.ok) {
    let message = 'サーバーでエラーが発生しました（' + res.status + '）';
    try {
      const body = await res.json();
      if (body && body.error) message = body.error;
    } catch { /* 本文がJSONでなければ既定のメッセージを使う */ }
    throw new Error(message);
  }
  return res.json();
}

const api = {
  getBoards: () => request('/api/boards'),
  getBoard: (id) => request('/api/boards/' + encodeURIComponent(id)),
};
