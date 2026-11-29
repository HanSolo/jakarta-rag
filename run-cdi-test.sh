#!/usr/bin/env bash
# Tests that @RegisterAIService(retrievalAugmentorName = "#default") of langchain4j-cdi picks up the default RetrievalAugmentor of this project.
# Builds examples/cdi-default (profile cdi), starts it on Payara Micro, runs CdiDefaultTest and stops the server. Needs Ollama.
#
# Usage:   ./run-cdi-test.sh
# Options (environment variables): PAYARA_MICRO_JAR / PAYARA_HOME (see start-payara.sh), PORT (8080), WAIT_SECONDS (600),
#   DEMO_OLLAMA_URL, DEMO_OLLAMA_MODEL (qwen3.8:27b), LANGCHAIN4J_CDI_VERSION (see examples/cdi-default/pom.xml)

set -euo pipefail

cd "$(dirname "$0")"

if [[ -z "${PAYARA_MICRO_JAR:-}" && -n "${PAYARA_HOME:-}" ]]; then
    PAYARA_MICRO_JAR="$(ls -1 "$PAYARA_HOME"/payara-micro*.jar 2>/dev/null | sort | tail -n 1 || true)"
fi
PAYARA_MICRO_JAR="${PAYARA_MICRO_JAR:-./payara-micro.jar}"
PORT="${PORT:-8080}"
WAIT_SECONDS="${WAIT_SECONDS:-600}"
export RAG_SOURCE_PATH="${RAG_SOURCE_PATH:-examples/payara-micro/docs}"
export DEMO_OLLAMA_URL="${DEMO_OLLAMA_URL:-http://localhost:11434}"
export DEMO_OLLAMA_MODEL="${DEMO_OLLAMA_MODEL:-qwen3.8:27b}"
WAR="examples/cdi-default/target/rag-cdi-demo.war"
BASE_URL="http://localhost:$PORT/rag-cdi-demo"
LOG="target/cdi-test.log"
MVN_OPTIONS=(-Pcdi)
if [[ -n "${LANGCHAIN4J_CDI_VERSION:-}" ]]; then MVN_OPTIONS+=("-Dlangchain4j.cdi.version=$LANGCHAIN4J_CDI_VERSION"); fi

mkdir -p target

if [[ ! -f "$PAYARA_MICRO_JAR" ]]; then echo "Payara Micro jar not found: $PAYARA_MICRO_JAR (set PAYARA_MICRO_JAR or PAYARA_HOME)" >&2; exit 1; fi
if curl -s -o /dev/null "http://localhost:$PORT/"; then echo "Something is already listening on port $PORT, stop it first." >&2; exit 1; fi

echo "Building examples/cdi-default ..."
mvn -q "${MVN_OPTIONS[@]}" -pl examples/cdi-default -am package -DskipTests

set -m
java -jar "$PAYARA_MICRO_JAR" --port "$PORT" --deploy "$WAR" > "$LOG" 2>&1 &
SERVER_PID=$!

stop_server() {
    kill -- "-$SERVER_PID" 2>/dev/null || kill "$SERVER_PID" 2>/dev/null || true
    wait "$SERVER_PID" 2>/dev/null || true
}
trap stop_server EXIT

echo "Waiting for $BASE_URL (log: $LOG)..."
READY=false
for ((second = 0; second < WAIT_SECONDS; second += 3)); do
    if ! kill -0 "$SERVER_PID" 2>/dev/null; then
        echo "The server stopped unexpectedly, last log lines:" >&2
        tail -n 40 "$LOG" >&2
        exit 1
    fi
    if curl -sf -o /dev/null "$BASE_URL/api/cdi/status"; then READY=true; break; fi
    sleep 3
done
if [[ "$READY" != "true" ]]; then
    echo "Timed out after ${WAIT_SECONDS}s, last log lines:" >&2
    tail -n 40 "$LOG" >&2
    exit 1
fi

echo "Server is up, running the test..."
# -am builds the library modules in the same run, nothing has to be installed into the local repository
mvn -q "${MVN_OPTIONS[@]}" -pl examples/cdi-default -am test "-Drag.base-url=$BASE_URL"
echo "OK: @RegisterAIService(retrievalAugmentorName = \"#default\") uses the default RetrievalAugmentor"
