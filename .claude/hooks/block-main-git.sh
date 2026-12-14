#!/bin/bash
# main ブランチ上での git commit / git push をブロックする PreToolUse hook
cmd=$(jq -r '.tool_input.command // ""')
if echo "$cmd" | grep -Eq '(^|[;&|[:space:]])git[[:space:]]+(commit|push)'; then
  branch=$(git rev-parse --abbrev-ref HEAD 2>/dev/null)
  if [ "$branch" = "main" ] || echo "$cmd" | grep -Eq 'git[[:space:]]+push[^;&|]*[[:space:]](origin[[:space:]]+)?(HEAD:)?main([[:space:]]|$)'; then
    echo "main への直接 commit/push は禁止です。Issue を作成し <type>/<issue番号>-<slug> ブランチで作業してください（CLAUDE.md 参照）。" >&2
    exit 2
  fi
fi
exit 0
