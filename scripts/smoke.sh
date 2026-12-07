#!/usr/bin/env bash
#
# Java 后端冒烟测试：注册 → 登录 → me → 建文档 → 列表 → 详情 → 更新 → 删除 → 刷新 → 登出
#
# 用法：
#   ./scripts/smoke.sh                          # 默认 http://127.0.0.1:3002
#   BASE=http://127.0.0.1:3002 ./scripts/smoke.sh
#   NODE_BASE=http://127.0.0.1:3001 ./scripts/smoke.sh   # 额外做一次跨后端令牌互认
#
# 依赖：curl、python3（均随 macOS 提供）

set -euo pipefail

BASE="${BASE:-http://127.0.0.1:3002}"
NODE_BASE="${NODE_BASE:-}"
USERNAME="smoke_$(date +%s)_$RANDOM"
PASSWORD="smoke-pass-123"
BODY_FILE="$(mktemp)"
trap 'rm -f "$BODY_FILE"' EXIT

pass() { printf '  \033[32mok\033[0m   %s\n' "$1"; }
fail() {
  printf '  \033[31mFAIL\033[0m %s\n' "$1" >&2
  [ -s "$BODY_FILE" ] && printf '       响应: %s\n' "$(cat "$BODY_FILE")" >&2
  exit 1
}

# api <METHOD> <PATH> [JSON] [BEARER] -> 输出状态码，响应体写入 $BODY_FILE
api() {
  local method="$1" path="$2" json="${3:-}" bearer="${4:-}"
  local args=(-sS -o "$BODY_FILE" -w '%{http_code}' -X "$method" "$BASE$path")
  [ -n "$json" ] && args+=(-H 'Content-Type: application/json' -d "$json")
  [ -n "$bearer" ] && args+=(-H "Authorization: Bearer $bearer")
  curl "${args[@]}"
}

# field <JSON 文件> <表达式，用 d 表示反序列化后的对象>
field() {
  python3 -c 'import json,sys; d=json.load(open(sys.argv[1])); print(eval(sys.argv[2]))' "$1" "$2"
}

expect_status() {
  [ "$1" = "$2" ] || fail "$3（期望 $2，实际 $1）"
  pass "$3"
}

echo "== 目标 $BASE"

status=$(curl -sS -o "$BODY_FILE" -w '%{http_code}' "$BASE/health")
expect_status "$status" 200 "GET /health"
[ "$(field "$BODY_FILE" "d['db']")" = "ok" ] || fail "健康检查 db 不为 ok"
pass "/health db=ok"

status=$(api POST /api/auth/register "{\"username\":\"$USERNAME\",\"password\":\"$PASSWORD\"}")
expect_status "$status" 201 "POST /api/auth/register"
ACCESS=$(field "$BODY_FILE" "d['accessToken']")
REFRESH=$(field "$BODY_FILE" "d['refreshToken']")
EXPIRES=$(field "$BODY_FILE" "d['expiresIn']")
[ "$EXPIRES" = "900" ] || fail "expiresIn 期望 900，实际 $EXPIRES"
pass "expiresIn=900"

status=$(api POST /api/auth/register "{\"username\":\"$USERNAME\",\"password\":\"$PASSWORD\"}")
expect_status "$status" 409 "重复注册返回 409"

status=$(api POST /api/auth/login "{\"username\":\"$USERNAME\",\"password\":\"$PASSWORD\"}")
expect_status "$status" 200 "POST /api/auth/login"
ACCESS=$(field "$BODY_FILE" "d['accessToken']")
REFRESH=$(field "$BODY_FILE" "d['refreshToken']")

status=$(api POST /api/auth/login "{\"username\":\"$USERNAME\",\"password\":\"wrong-pass\"}")
expect_status "$status" 401 "错误密码返回 401"

status=$(api GET /api/auth/me "" "$ACCESS")
expect_status "$status" 200 "GET /api/auth/me"
[ "$(field "$BODY_FILE" "d['username']")" = "$USERNAME" ] || fail "me 返回的用户名不一致"
pass "me.username=$USERNAME"

status=$(api GET /api/documents "")
expect_status "$status" 401 "无令牌访问文档列表返回 401"
[ "$(field "$BODY_FILE" "d['statusCode']")" = "401" ] || fail "401 响应体缺少 statusCode"

status=$(api POST /api/documents '{}' "$ACCESS")
expect_status "$status" 201 "POST /api/documents（空 body）"
DOC_ID=$(field "$BODY_FILE" "d['id']")
[ "$(field "$BODY_FILE" "d['title']")" = "未命名文档" ] || fail "缺省标题不为「未命名文档」"
pass "缺省标题正确"

status=$(api GET /api/documents "" "$ACCESS")
expect_status "$status" 200 "GET /api/documents"
[ "$(field "$BODY_FILE" "len(d)")" = "1" ] || fail "列表应只有 1 条（新建用户的隔离性）"
pass "列表仅本人 1 条"

status=$(api GET "/api/documents/$DOC_ID" "" "$ACCESS")
expect_status "$status" 200 "GET /api/documents/{id}"

status=$(api PUT "/api/documents/$DOC_ID" '{"content":"# hello"}' "$ACCESS")
expect_status "$status" 200 "PUT /api/documents/{id}（部分更新）"
[ "$(field "$BODY_FILE" "d['content']")" = "# hello" ] || fail "content 未更新"
[ "$(field "$BODY_FILE" "d['title']")" = "未命名文档" ] || fail "部分更新不应改动 title"
pass "部分更新只改 content"

status=$(api GET "/api/documents/does-not-exist" "" "$ACCESS")
expect_status "$status" 404 "访问不存在的文档返回 404"

status=$(api DELETE "/api/documents/$DOC_ID" "" "$ACCESS")
expect_status "$status" 204 "DELETE /api/documents/{id}"

status=$(api GET "/api/documents/$DOC_ID" "" "$ACCESS")
expect_status "$status" 404 "删除后再读取返回 404"

OLD_REFRESH="$REFRESH"
status=$(api POST /api/auth/refresh "{\"refreshToken\":\"$OLD_REFRESH\"}")
expect_status "$status" 200 "POST /api/auth/refresh"
REFRESH=$(field "$BODY_FILE" "d['refreshToken']")
ACCESS=$(field "$BODY_FILE" "d['accessToken']")

status=$(api POST /api/auth/refresh "{\"refreshToken\":\"$OLD_REFRESH\"}")
expect_status "$status" 401 "旧 refreshToken 已失效"

status=$(api POST /api/auth/logout "{\"refreshToken\":\"$REFRESH\"}" "$ACCESS")
expect_status "$status" 204 "POST /api/auth/logout"

status=$(api POST /api/auth/refresh "{\"refreshToken\":\"$REFRESH\"}")
expect_status "$status" 401 "登出后 refreshToken 失效"

if [ -n "$NODE_BASE" ]; then
  echo "== 跨后端互认 $NODE_BASE"
  status=$(curl -sS -o "$BODY_FILE" -w '%{http_code}' -X POST \
    -H 'Content-Type: application/json' \
    -d "{\"username\":\"$USERNAME\",\"password\":\"$PASSWORD\"}" \
    "$NODE_BASE/api/auth/login")
  expect_status "$status" 200 "Node 后端登录同一账号（共享库校验）"
  NODE_ACCESS=$(field "$BODY_FILE" "d['accessToken']")

  status=$(api GET /api/auth/me "" "$NODE_ACCESS")
  expect_status "$status" 200 "Node 签发的令牌访问 Java /api/auth/me"
  [ "$(field "$BODY_FILE" "d['username']")" = "$USERNAME" ] || fail "跨后端 me 用户名不一致"
  pass "令牌互认通过"
fi

echo "全部通过。"