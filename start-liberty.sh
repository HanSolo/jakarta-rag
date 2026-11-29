#!/usr/bin/env bash
# Starts the Jakarta RAG demo on Open Liberty (foreground, stop with Ctrl+C).
#
# Usage:   ./start-liberty.sh
# Options (environment variables):
#   RAG_SOURCE_PATH    folder with the documents        (default: examples/payara-micro/docs)
#   DEMO_OLLAMA_URL    Ollama base url, used by /ask    (default: http://localhost:11434)
#   DEMO_OLLAMA_MODEL  Ollama model, used by /ask       (default: qwen3.8:27b)
#
# The first run downloads the Open Liberty runtime and features through Maven.

set -euo pipefail

cd "$(dirname "$0")"

export RAG_SOURCE_PATH="${RAG_SOURCE_PATH:-$(pwd)/examples/payara-micro/docs}"
export DEMO_OLLAMA_URL="${DEMO_OLLAMA_URL:-http://localhost:11434}"
export DEMO_OLLAMA_MODEL="${DEMO_OLLAMA_MODEL:-qwen3.8:27b}"

if [[ ! -d "$RAG_SOURCE_PATH" ]]; then
    echo "Document folder not found: $RAG_SOURCE_PATH" >&2
    exit 1
fi

if [[ ! -f examples/payara-micro/target/rag-demo.war ]]; then
    echo "Building the project..."
    mvn -q clean package
fi

echo "RAG_SOURCE_PATH=$RAG_SOURCE_PATH"
echo "Try: curl \"http://localhost:9080/rag-demo/api/rag/search?q=opening+hours\""
echo "     curl -G \"http://localhost:9080/rag-demo/api/rag/ask\" --data-urlencode \"q=Can I feed the ducks bread?\""

# Maven only creates the server and installs its features. The server is started directly, because
# liberty:run would try to deploy the pom module itself as an application.
mvn -f examples/liberty/pom.xml liberty:create liberty:install-feature

SERVER_SCRIPT="examples/liberty/target/liberty/wlp/bin/server"
if [[ ! -x "$SERVER_SCRIPT" ]]; then
    echo "Liberty server script not found: $SERVER_SCRIPT" >&2
    exit 1
fi

exec "$SERVER_SCRIPT" run ragDemo
