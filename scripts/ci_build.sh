#!/usr/bin/env bash
set -e
export GH_REPO="antigravistand/extera-liquid-glass"

python3 scripts/check_code.py $(git diff --name-only)

git add --sparse -A
if ! git diff --cached --quiet; then
  git commit -m "${1:-Update Liquid Glass mod}"
else
  printf '\033[1;93m⚠ Нет новых изменений для коммита\033[0m\n'
fi

PREV_ID=$(gh run list -b mod/liquid-glass -L 1 --json databaseId -q '.[0].databaseId' 2>/dev/null || echo "")
git push -u origin mod/liquid-glass
echo "Waiting for new GitHub Actions run..."
RUN_ID=""
for _ in $(seq 1 30); do
  CAND=$(gh run list -b mod/liquid-glass -L 1 --json databaseId -q '.[0].databaseId' 2>/dev/null || echo "")
  if [ -n "$CAND" ] && [ "$CAND" != "$PREV_ID" ]; then RUN_ID="$CAND"; break; fi
  sleep 2
done

if [ -z "$RUN_ID" ]; then
  printf '\033[1;93m⚠ Сборка не стартовала. Проверь вкладку Actions в форке.\033[0m\n'
  exit 1
fi

echo "Watching RUN_ID=$RUN_ID (устойчивый режим)"
while true; do
  INFO=$(gh run view "$RUN_ID" --json status,conclusion -q '"\(.status) \(.conclusion)"' 2>/dev/null || echo "net_err")
  echo "[$(date +%H:%M:%S)] Статус $RUN_ID: $INFO"
  [[ "$INFO" == completed* ]] && break
  sleep 15
done

if [[ "$INFO" == "completed success" ]]; then
  mkdir -p /sdcard/Download/extera_apk_tmp
  gh run download "$RUN_ID" -n extera-liquid-glass-arm64 -D /sdcard/Download/extera_apk_tmp
  find /sdcard/Download/extera_apk_tmp -type f -name "*.apk" -exec cp -f {} /sdcard/Download/ \;
  rm -rf /sdcard/Download/extera_apk_tmp
  printf '\033[1;92m✔ ГОТОВО! APK сохранён в /sdcard/Download/\033[0m\n'
  ls -lh /sdcard/Download/*.apk
else
  LOG="/sdcard/Download/build_fail_${RUN_ID}.log"
  gh run view "$RUN_ID" --log-failed > "$LOG" 2>&1 || true
  printf '\033[1;93m⚠ Сборка упала (%s). Полный лог: %s\033[0m\n' "$INFO" "$LOG"
  grep -iE "e: file:|error:|failure:|what went wrong|warning: failed" "$LOG" | head -n 35 | while IFS= read -r l; do printf '\033[1;93m%s\033[0m\n' "$l"; done
  exit 1
fi
