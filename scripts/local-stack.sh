#!/usr/bin/env sh

single_url="${BASE_URL:-http://localhost:${HOST_APP_PORT:-8080}}"
app_a_url="http://localhost:${HOST_APP_A_PORT:-8081}"
app_b_url="${HOST_APP_B_URL:-http://localhost:${HOST_APP_B_PORT:-8082}}"

is_running() {
  curl -fsS --max-time 2 "$1/actuator/health" >/dev/null 2>&1
}

primary_app_url() {
  if is_running "$single_url"; then
    printf "%s\n" "$single_url"
    return
  fi
  if is_running "$app_a_url"; then
    printf "%s\n" "$app_a_url"
    return
  fi
  printf "Не найдено работающее приложение. Запустите make up или make talk-up.\n" >&2
  return 1
}

post_primary() {
  path="$1"
  base_url="$(primary_app_url)"
  curl -fsS -X POST "$base_url$path"
  printf "\n"
}

post_all_running() {
  path="$1"
  primary="$(primary_app_url)"
  curl -fsS -X POST "$primary$path"
  printf "\n"
  if [ "$primary" != "$app_b_url" ] && is_running "$app_b_url"; then
    curl -fsS -X POST "$app_b_url$path"
    printf "\n"
  fi
}
