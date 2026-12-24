#!/bin/sh
# Stops only the programs that start.sh started. Your data is kept.
set -eu
cd "$(dirname "$0")"

stop() {
    file=".run/$1.pid"
    [ -f "$file" ] || return 0
    pid=$(cat "$file")
    # Process ids are reused, so check this is still our program.
    case "$(ps -ww -p "$pid" -o command= 2>/dev/null)" in
        *"$2"*)
            kill "$pid"
            i=0
            while kill -0 "$pid" 2>/dev/null && [ "$i" -lt 20 ]; do sleep 0.5; i=$((i + 1)); done
            echo "Stopped the $1."
            ;;
    esac
    rm -f "$file"
}
stop website "next"
stop server "atmanirbhar-server.jar"
docker compose stop >/dev/null 2>&1 || true
echo "Everything is stopped."
