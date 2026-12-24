#!/bin/sh
# Starts the database, server and website on this computer. Use ./stop.sh to stop them.
set -eu
cd "$(dirname "$0")"
ROOT=$(pwd)
RUN="$ROOT/.run"
umask 077
mkdir -p "$RUN"

fail() { echo "$1" >&2; exit 1; }
for tool in docker mvn npm curl; do
    command -v "$tool" >/dev/null || fail "Please install $tool first. See README.md."
done
docker info >/dev/null 2>&1 || fail "Please open Docker Desktop first."
# Use the first Java that is 21 or newer. Many computers have an older one set as the default.
java_version() { "$1/bin/java" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p'; }
FOUND=""
for home in "${JAVA_HOME:-}" "$(/usr/libexec/java_home -v 21+ 2>/dev/null || true)" /opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home; do
    if [ -x "$home/bin/java" ] && [ "$(java_version "$home")" -ge 21 ] 2>/dev/null; then FOUND=$home; break; fi
done
[ -n "$FOUND" ] || fail "Please install Java 21 or newer. See README.md."
export JAVA_HOME="$FOUND"
for port in 8085 3100; do
    if lsof -nP -t -iTCP:$port -sTCP:LISTEN >/dev/null 2>&1; then
        fail "Port $port is already in use. If this app is running, use ./stop.sh first."
    fi
done

wait_for() {
    i=0
    until curl -fs -o /dev/null "$1"; do
        i=$((i + 1))
        if [ "$i" -ge 60 ] || ! kill -0 "$(cat "$RUN/$2.pid")" 2>/dev/null; then
            tail -n 20 "$RUN/$2.log" >&2
            "$ROOT/stop.sh" >/dev/null 2>&1 || true
            fail "The $2 did not start. The full log is .run/$2.log."
        fi
        sleep 1
    done
}

echo "Starting the database…"
docker compose up -d --wait >/dev/null 2>&1 || fail "The database did not start. Try: docker compose up"
echo "Building. The first time takes a few minutes…"
(cd server && mvn -q -DskipTests package)
cd web
if [ ! -d node_modules ] || [ package-lock.json -nt node_modules/.package-lock.json ]; then npm ci --no-audit --no-fund; fi
export NEXT_TELEMETRY_DISABLED=1
npm run -s build >"$RUN/build.log" 2>&1 || { cat "$RUN/build.log" >&2; fail "The website did not build."; }
cd ..

nohup "$JAVA_HOME/bin/java" -jar server/target/atmanirbhar-server.jar --spring.profiles.active=local >"$RUN/server.log" 2>&1 </dev/null &
echo $! >"$RUN/server.pid"
wait_for http://127.0.0.1:8085/api/options server
cd web
nohup node node_modules/next/dist/bin/next start -H 127.0.0.1 -p 3100 >"$RUN/website.log" 2>&1 </dev/null &
echo $! >"$RUN/website.pid"
cd ..
wait_for http://127.0.0.1:3100 website
echo "Ready: http://127.0.0.1:3100"
