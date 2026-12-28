#!/usr/bin/env bash
# Check the page, session game flow, and graceful shutdown.
# Usage: smoke-image.sh <image>
set -euo pipefail

image=${1:?image is required}
id=''
cookie=''
cleanup() {
  local rc=$?
  if [[ $rc -ne 0 && -n $id ]]; then docker logs "$id" >&2 || true; fi
  if [[ -n $cookie ]]; then rm -f "$cookie"; fi
  if [[ -n $id ]]; then docker rm -f "$id" >/dev/null 2>&1 || true; fi
  exit "$rc"
}
trap cleanup EXIT

# Render replaces /tmp when it starts the image, so files put there are lost.
id=$(docker run -d --tmpfs /tmp:mode=1777 --memory=512m --cpus=0.5 -p 127.0.0.1::8080 "$image")
base="http://$(docker port "$id" 8080/tcp | head -n 1)"
cookie=$(mktemp)

get_with_retry() {
  curl -fsS --max-time 10 --retry 10 --retry-delay 1 --retry-all-errors "$@"
}
page=$(get_with_retry -c "$cookie" -b "$cookie" "$base/")
[[ $page == *reversi_field* ]]
script=$(curl -fsS --max-time 10 "$base/js/func.js")
[[ $script == *reversiPlay* ]]

reset=$(curl -fsS --max-time 10 -c "$cookie" -b "$cookie" -d 'func=reset' "$base/FrontController")
[[ $reset == *'[SUCCESS]'* ]]
play=$(curl -fsS --max-time 10 -c "$cookie" -b "$cookie" -d 'func=reversiPlay&y=2&x=4' "$base/FrontController")
[[ $play == *'[SUCCESS]'* && $play == *'DrawSingle'* ]]
invalid=$(curl -fsS --max-time 10 -c "$cookie" -b "$cookie" -d 'func=reversiPlay&y=2&x=4' "$base/FrontController")
[[ $invalid == *'そのマスには置けません'* ]]

start=$(date +%s)
docker stop --time 10 "$id" >/dev/null
elapsed=$(( $(date +%s) - start ))
[[ $elapsed -le 10 ]]
exit_code=$(docker inspect -f '{{.State.ExitCode}}' "$id")
[[ $exit_code != 137 ]]
echo "$image passed the image smoke check"
