#!/usr/bin/env bash
# Starts the Jakarta RAG demo on Payara Micro.
#
# Usage:   ./start-payara.sh
# Options (environment variables):
#   PAYARA_MICRO_JAR   path to the Payara Micro jar     (default: payara-micro*.jar in $PAYARA_HOME if that is set, else ./payara-micro.jar)
#   RAG_SOURCE_PATH    folder with the documents        (default: examples/payara-micro/docs)
#   PORT               HTTP port                        (default: 8080)
#   DEMO_OLLAMA_URL    Ollama base url, used by /ask    (default: http://localhost:11434)
#   DEMO_OLLAMA_MODEL  Ollama model, used by /ask       (default: qwen3.8:27b)
#
# If examples/payara-micro/target/rag-demo.jar exists (a Payara Micro uber jar), it is started directly instead.

set -euo pipefail

cd "$(dirname "$0")"

# Explicit PAYARA_MICRO_JAR wins, then the newest payara-micro*.jar in $PAYARA_HOME, then ./payara-micro.jar
if [[ -z "${PAYARA_MICRO_JAR:-}" && -n "${PAYARA_HOME:-}" ]]; then
    PAYARA_MICRO_JAR="$(ls -1 "$PAYARA_HOME"/payara-micro*.jar 2>/dev/null | sort | tail -n 1 || true)"
fi
PAYARA_MICRO_JAR="${PAYARA_MICRO_JAR:-./payara-micro.jar}"
PORT="${PORT:-8080}"
export RAG_SOURCE_PATH="${RAG_SOURCE_PATH:-examples/payara-micro/docs}"
export DEMO_OLLAMA_URL="${DEMO_OLLAMA_URL:-http://localhost:11434}"
export DEMO_OLLAMA_MODEL="${DEMO_OLLAMA_MODEL:-qwen3.8:27b}"

WAR="examples/payara-micro/target/rag-demo.war"
UBER_JAR="examples/payara-micro/target/rag-demo.jar"

if [[ ! -d "$RAG_SOURCE_PATH" ]]; then
    echo "Document folder not found: $RAG_SOURCE_PATH" >&2
    exit 1
fi

echo "RAG_SOURCE_PATH=$RAG_SOURCE_PATH"
echo "Try: curl \"http://localhost:$PORT/rag-demo/api/rag/search?q=opening+hours\""
echo "     curl \"http://localhost:$PORT/rag-demo/api/rag/ask?q=Can+I+feed+the+ducks+bread\""

if [[ -f "$UBER_JAR" ]]; then
    exec java -jar "$UBER_JAR" --port "$PORT"
fi

if [[ ! -f "$WAR" ]]; then
    echo "Build first: mvn clean package" >&2
    exit 1
fi

if [[ ! -f "$PAYARA_MICRO_JAR" ]]; then
    echo "Payara Micro jar not found: $PAYARA_MICRO_JAR (set PAYARA_MICRO_JAR)" >&2
    exit 1
fi

exec java -jar "$PAYARA_MICRO_JAR" --port "$PORT" --deploy "$WAR"
