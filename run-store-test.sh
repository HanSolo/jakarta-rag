#!/usr/bin/env bash
# Restart test for the stores: starts Payara Micro, checks that the documents are found, stops it, starts it again and checks that the
# second start did not ingest anything (it loaded the snapshot or found the segments in the database).
#
# Usage:   ./run-store-test.sh snapshot|pgvector|jvector
#   snapshot   rag.store.file=target/store-test/snapshot.json, the in-memory store is written to and loaded from that file
#   pgvector   starts PostgreSQL with pgvector in Docker (image pgvector/pgvector:pg17, port 5432), needs "mvn clean package -Ppgvector"
#   jvector    embedded JVector index in target/store-test/jvector/, needs "mvn clean package -Pjvector"
#
# Needs a WAR (examples/payara-micro/target/rag-demo.war) and PAYARA_MICRO_JAR or PAYARA_HOME (see start-payara.sh).
# Options: WAIT_SECONDS=300 (how long to wait for the documents after each start), PG_PORT=5432
# Logs: target/store-test-1.log and target/store-test-2.log

set -euo pipefail

cd "$(dirname "$0")"

MODE="${1:-}"
case "$MODE" in
    snapshot|pgvector|jvector) ;;
    *) echo "Usage: $0 snapshot|pgvector|jvector" >&2; exit 2 ;;
esac

WAIT_SECONDS="${WAIT_SECONDS:-300}"
PG_PORT="${PG_PORT:-5432}"
BASE_URL="http://localhost:8080/rag-demo"
DEMO_WAR="examples/payara-micro/target/rag-demo.war"
CONTAINER="rag-store-test-pg"

mkdir -p target/store-test

if [[ ! -f "$DEMO_WAR" ]]; then
    echo "No WAR found. Build it with: mvn clean package$([[ "$MODE" == "pgvector" ]] && echo " -Ppgvector")" >&2
    exit 1
fi
if [[ "$MODE" == "pgvector" ]] && ! unzip -l "$DEMO_WAR" | grep -qi "rag-cdi-pgvector"; then
    echo "$DEMO_WAR has no pgvector module. Build it with: mvn clean package -Ppgvector" >&2
    exit 1
fi
if [[ "$MODE" == "jvector" ]] && ! unzip -l "$DEMO_WAR" | grep -qi "rag-cdi-jvector"; then
    echo "$DEMO_WAR has no JVector module. Build it with: mvn clean package -Pjvector" >&2
    exit 1
fi
if curl -s -o /dev/null "http://localhost:8080/"; then
    echo "Something is already listening on port 8080, stop it first." >&2
    exit 1
fi

SERVER_PID=""
stop_server() {
    if [[ -n "$SERVER_PID" ]]; then
        kill -- "-$SERVER_PID" 2>/dev/null || kill "$SERVER_PID" 2>/dev/null || true
        wait "$SERVER_PID" 2>/dev/null || true
        SERVER_PID=""
    fi
}
cleanup() {
    stop_server
    if [[ "$MODE" == "pgvector" ]]; then docker rm -f "$CONTAINER" >/dev/null 2>&1 || true; fi
}
trap cleanup EXIT

if [[ "$MODE" == "snapshot" ]]; then
    rm -f target/store-test/snapshot.json target/store-test/snapshot.json.tmp
    export RAG_STORE_FILE="$(pwd)/target/store-test/snapshot.json"
elif [[ "$MODE" == "jvector" ]]; then
    rm -rf target/store-test/jvector
    export RAG_STORE_TYPE=jvector RAG_JVECTOR_PATH="$(pwd)/target/store-test/jvector/index"
else
    docker rm -f "$CONTAINER" >/dev/null 2>&1 || true
    echo "Starting PostgreSQL with pgvector..."
    docker run -d --name "$CONTAINER" -e POSTGRES_PASSWORD=rag -e POSTGRES_DB=rag -p "$PG_PORT:5432" pgvector/pgvector:pg17 >/dev/null
    for ((second = 0; second < 60; second += 2)); do
        if docker exec "$CONTAINER" pg_isready -U postgres -d rag >/dev/null 2>&1; then break; fi
        sleep 2
    done
    # pg_isready can answer during the init phase of the image, give the final restart of the init script time to finish
    sleep 5
    docker exec "$CONTAINER" pg_isready -U postgres -d rag >/dev/null
    docker exec "$CONTAINER" psql -U postgres -d rag -c "CREATE EXTENSION IF NOT EXISTS vector" >/dev/null
    export RAG_STORE_TYPE=pgvector RAG_PGVECTOR_HOST=localhost RAG_PGVECTOR_PORT="$PG_PORT" RAG_PGVECTOR_DATABASE=rag RAG_PGVECTOR_USER=postgres RAG_PGVECTOR_PASSWORD=rag
fi

run_server() {
    local log="$1"
    set -m
    ./start-payara.sh > "$log" 2>&1 &
    SERVER_PID=$!
    set +m
    local started=$SECONDS
    for ((second = 0; second < WAIT_SECONDS; second += 2)); do
        if ! kill -0 "$SERVER_PID" 2>/dev/null; then echo "The server stopped unexpectedly, last log lines:" >&2; tail -n 30 "$log" >&2; exit 1; fi
        if curl -sf "$BASE_URL/api/rag/search?q=opening+hours" 2>/dev/null | grep -q "08:00 to 17:00"; then
            echo "  documents found $((SECONDS - started)) s after the start"
            return 0
        fi
        sleep 2
    done
    echo "The documents were not found within ${WAIT_SECONDS}s, last log lines:" >&2
    tail -n 30 "$log" >&2
    exit 1
}

echo "First start (ingests the documents)..."
run_server target/store-test-1.log
if ! grep -q "Ingested " target/store-test-1.log; then echo "The first start did not ingest anything, see target/store-test-1.log" >&2; exit 1; fi
if [[ "$MODE" == "snapshot" ]] && [[ ! -s "$RAG_STORE_FILE" ]]; then echo "No snapshot was written to $RAG_STORE_FILE, see target/store-test-1.log" >&2; exit 1; fi
stop_server
sleep 3

echo "Second start (must not ingest again)..."
run_server target/store-test-2.log
if grep -q "Ingested " target/store-test-2.log; then echo "The second start ingested documents again, see target/store-test-2.log" >&2; exit 1; fi
if ! grep -q "already in the store and unchanged" target/store-test-2.log; then echo "The second start did not report unchanged documents, see target/store-test-2.log" >&2; exit 1; fi
if [[ "$MODE" == "snapshot" ]] && ! grep -q "Loading the store snapshot" target/store-test-2.log; then echo "The second start did not load the snapshot, see target/store-test-2.log" >&2; exit 1; fi

echo "Store test passed ($MODE)"
