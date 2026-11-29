#!/usr/bin/env bash
# Starts the Jakarta RAG demo on WildFly (foreground, stop with Ctrl+C).
#
# Usage:   ./start-wildfly.sh
# Options (environment variables):
#   RAG_SOURCE_PATH    folder with the documents        (default: examples/payara-micro/docs)
#   PORT               HTTP port                        (default: 8080, so stop the Payara demo first)
#   DEMO_OLLAMA_URL    Ollama base url, used by /ask    (default: http://localhost:11434)
#   DEMO_OLLAMA_MODEL  Ollama model, used by /ask       (default: qwen3.8:27b)
#
# The first run provisions a trimmed WildFly server (target/server) through Maven, which downloads it.

set -euo pipefail

cd "$(dirname "$0")"

PORT="${PORT:-8080}"
export RAG_SOURCE_PATH="${RAG_SOURCE_PATH:-$(pwd)/examples/payara-micro/docs}"
export DEMO_OLLAMA_URL="${DEMO_OLLAMA_URL:-http://localhost:11434}"
export DEMO_OLLAMA_MODEL="${DEMO_OLLAMA_MODEL:-qwen3.8:27b}"

WAR="examples/payara-micro/target/rag-demo.war"
SERVER_DIR="examples/wildfly/target/server"

if [[ ! -d "$RAG_SOURCE_PATH" ]]; then
    echo "Document folder not found: $RAG_SOURCE_PATH" >&2
    exit 1
fi

if [[ ! -f "$WAR" ]]; then
    echo "Building the project..."
    mvn -q clean package
fi

if [[ ! -x "$SERVER_DIR/bin/standalone.sh" ]]; then
    echo "Provisioning WildFly..."
    mvn -f examples/wildfly/pom.xml wildfly:provision
fi

if [[ ! -x "$SERVER_DIR/bin/standalone.sh" ]]; then
    echo "WildFly start script not found: $SERVER_DIR/bin/standalone.sh" >&2
    exit 1
fi

cp "$WAR" "$SERVER_DIR/standalone/deployments/rag-demo.war"

echo "RAG_SOURCE_PATH=$RAG_SOURCE_PATH"
echo "Try: curl \"http://localhost:$PORT/rag-demo/api/rag/search?q=opening+hours\""
echo "     curl -G \"http://localhost:$PORT/rag-demo/api/rag/ask\" --data-urlencode \"q=Can I feed the ducks bread?\""

exec "$SERVER_DIR/bin/standalone.sh" -Djboss.http.port="$PORT"
