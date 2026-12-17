'use strict';
const js = require('@eslint/js');
const globals = require('globals');

module.exports = [
  js.configs.recommended,
  {
    files: ['frontend/**/*.js'],
    languageOptions: {
      ecmaVersion: 'latest',
      sourceType: 'script', // <script> で順に読み込む形（ES モジュールではない）
      globals: globals.browser,
    },
    rules: {
      eqeqeq: ['error', 'always', { null: 'ignore' }], // == null は「null か undefined」の意味で使う
      'no-var': 'error',
      'prefer-const': 'error',
    },
  },
  {
    files: ['frontend/app.js'],
    languageOptions: { globals: { api: 'readonly' } }, // api.js が定義する
  },
];
