#!/bin/bash
set -Eeuo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND_DIR="$ROOT_DIR/backend"
FRONTEND_DIR="$ROOT_DIR/frontend"
ENV_FILE="$BACKEND_DIR/.env.local"
LOG_DIR="$ROOT_DIR/.local/logs"
BACKEND_LOG="$LOG_DIR/backend.log"
FRONTEND_LOG="$LOG_DIR/frontend.log"
BACKEND_PID=""
FRONTEND_PID=""

is_project_process() {
  local service="$1"
  local process_command="$2"

  case "$service" in
    backend)
      [[ "$process_command" == *"$BACKEND_DIR/target/classes"* \
        && "$process_command" == *"dev.message.MessageApplication"* ]]
      ;;
    frontend)
      [[ "$process_command" == *"$FRONTEND_DIR/node_modules/.bin/vite"* ]]
      ;;
    *)
      return 1
      ;;
  esac
}

stop_project_listeners() {
  local service="$1"
  local port="$2"
  local allow_unrelated="${3:-false}"
  local listener_pids=""
  local pid=""
  local process_command=""
  local remaining=""

  listener_pids="$(lsof -tiTCP:"$port" -sTCP:LISTEN 2>/dev/null || true)"
  for pid in $listener_pids; do
    process_command="$(ps -p "$pid" -o command= 2>/dev/null || true)"
    if ! is_project_process "$service" "$process_command"; then
      if [[ "$allow_unrelated" == "true" ]]; then
        continue
      fi
      echo "Port $port başka bir uygulama tarafından kullanılıyor (PID $pid); bu sürece dokunmadım." >&2
      return 1
    fi
  done

  for pid in $listener_pids; do
    process_command="$(ps -p "$pid" -o command= 2>/dev/null || true)"
    is_project_process "$service" "$process_command" || continue
    echo "Eski $service süreci durduruluyor (PID $pid, port $port)..."
    kill -TERM "$pid" 2>/dev/null || true
  done

  for _ in {1..25}; do
    remaining=""
    for pid in $listener_pids; do
      process_command="$(ps -p "$pid" -o command= 2>/dev/null || true)"
      if is_project_process "$service" "$process_command" \
        && lsof -a -p "$pid" -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
        remaining="$remaining $pid"
      fi
    done
    [[ -z "$remaining" ]] && return 0
    sleep 0.2
  done

  for pid in $remaining; do
    process_command="$(ps -p "$pid" -o command= 2>/dev/null || true)"
    if is_project_process "$service" "$process_command" \
      && lsof -a -p "$pid" -iTCP:"$port" -sTCP:LISTEN >/dev/null 2>&1; then
      echo "Eski $service süreci yanıt vermedi; kapatılıyor (PID $pid)." >&2
      kill -KILL "$pid" 2>/dev/null || true
    fi
  done
}

stop_services() {
  trap - EXIT INT TERM
  for pid in "$BACKEND_PID" "$FRONTEND_PID"; do
    if [[ -n "$pid" ]] && kill -0 "$pid" 2>/dev/null; then
      kill "$pid" 2>/dev/null || true
    fi
  done
  wait 2>/dev/null || true
  if [[ -n "$BACKEND_PID" ]]; then
    stop_project_listeners backend "${SERVER_PORT:-8080}" true || true
  fi
  if [[ -n "$FRONTEND_PID" ]]; then
    for port in 5173 5174; do
      stop_project_listeners frontend "$port" true || true
    done
  fi
}
trap stop_services EXIT INT TERM

for command in java mvn npm curl nc lsof ps; do
  if ! command -v "$command" >/dev/null 2>&1; then
    echo "Gerekli komut bulunamadı: $command" >&2
    exit 1
  fi
done

if [[ ! -f "$ENV_FILE" ]]; then
  echo "Yerel ortam dosyası yok: $ENV_FILE" >&2
  echo "Önce backend/.env.local.example dosyasını backend/.env.local olarak kopyalayıp DB bilgilerini gir." >&2
  exit 1
fi

if grep -q 'CHANGE_ME' "$ENV_FILE"; then
  echo "$ENV_FILE içindeki örnek değerleri gerçek yerel PostgreSQL bilgileriyle değiştir." >&2
  exit 1
fi

if ! nc -z 127.0.0.1 5432 >/dev/null 2>&1; then
  if [[ -d /Applications/DBngin.app ]]; then
    echo "PostgreSQL başlatılıyor: DBngin açılıyor..."
    open -a DBngin || true
  fi

  for _ in {1..30}; do
    nc -z 127.0.0.1 5432 >/dev/null 2>&1 && break
    sleep 1
  done
fi

if ! nc -z 127.0.0.1 5432 >/dev/null 2>&1; then
  echo "PostgreSQL localhost:5432 üzerinde çalışmıyor. DBngin'de PostgreSQL motorunu başlatıp tekrar dene." >&2
  exit 1
fi

if [[ ! -d "$FRONTEND_DIR/node_modules" ]]; then
  echo "Frontend paketleri kuruluyor..."
  (cd "$FRONTEND_DIR" && npm install)
fi

if [[ "$(uname -s)" == "Darwin" ]] && command -v /usr/libexec/java_home >/dev/null 2>&1; then
  JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null || /usr/libexec/java_home -v 17 2>/dev/null || true)"
  if [[ -n "$JAVA_HOME" ]]; then
    export JAVA_HOME
    export PATH="$JAVA_HOME/bin:$PATH"
  fi
fi

set -a
source "$ENV_FILE"
set +a

BACKEND_PORT="${SERVER_PORT:-8080}"
stop_project_listeners backend "$BACKEND_PORT"
stop_project_listeners frontend 5173
stop_project_listeners frontend 5174 true

mkdir -p "$LOG_DIR"
(cd "$BACKEND_DIR" && mvn -q spring-boot:run) >"$BACKEND_LOG" 2>&1 &
BACKEND_PID=$!
(cd "$FRONTEND_DIR" && npm run dev -- --host 127.0.0.1 --strictPort) >"$FRONTEND_LOG" 2>&1 &
FRONTEND_PID=$!

wait_for_url() {
  local name="$1"
  local url="$2"
  local pid="$3"
  for _ in {1..90}; do
    if curl --silent --fail --output /dev/null "$url"; then
      printf '%s hazır: %s\n' "$name" "$url"
      return 0
    fi
    if ! kill -0 "$pid" 2>/dev/null; then
      echo "$name başlatılamadı. Günlük: $LOG_DIR" >&2
      return 1
    fi
    sleep 1
  done
  echo "$name zamanında başlamadı. Günlük: $LOG_DIR" >&2
  return 1
}

wait_for_url "Backend" "http://127.0.0.1:${SERVER_PORT:-8080}/api/auth/csrf" "$BACKEND_PID"
wait_for_url "Frontend" "http://127.0.0.1:5173/" "$FRONTEND_PID"

echo "Uygulama hazır: http://127.0.0.1:5173"
echo "Durdurmak için bu terminalde Ctrl+C kullan."
echo "Günlükler: $LOG_DIR"

while true; do
  if ! kill -0 "$BACKEND_PID" 2>/dev/null; then
    echo "Backend durdu. Günlük: $BACKEND_LOG" >&2
    exit 1
  fi
  if ! kill -0 "$FRONTEND_PID" 2>/dev/null; then
    echo "Frontend durdu. Günlük: $FRONTEND_LOG" >&2
    exit 1
  fi
  sleep 2
done
