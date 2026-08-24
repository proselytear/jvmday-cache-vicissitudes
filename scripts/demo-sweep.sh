#!/usr/bin/env sh
set -eu

DEMOS="${DEMOS:-00 01 02 03 04 05 06 07 08 09 10 11 12 13 14 15}"
LOG_DIR="${LOG_DIR:-.demo-sweep/$(date +%Y%m%d-%H%M%S)}"

mkdir -p "$LOG_DIR"

printf "Журналы полного прогона: %s\n" "$LOG_DIR"

printf "Запуск двух экземпляров приложения...\n"
make talk-up

for demo in $DEMOS; do
  target="demo-$demo"
  log_file="$LOG_DIR/$target.log"
  printf "Запуск %s...\n" "$target"
  if SKIP_TALK_UP=true make "$target" >"$log_file" 2>&1; then
    printf "ГОТОВО %s\n" "$target"
  else
    printf "ОШИБКА %s. Журнал: %s\n" "$target" "$log_file" >&2
    tail -n 120 "$log_file" >&2
    exit 1
  fi
done

printf "Все сценарии завершены успешно. Журналы: %s\n" "$LOG_DIR"
