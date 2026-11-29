#!/usr/bin/env bash
# Starts the Jakarta RAG demo on Eclipse GlassFish 8 (foreground, stop with Ctrl+C, which also stops the domain).
#
# Usage:   ./start-glassfish.sh
# Options (environment variables):
#   RAG_SOURCE_PATH    folder with the documents        (default: examples/payara-micro/docs)
#   DEMO_OLLAMA_URL    Ollama base url, used by /ask    (default: http://localhost:11434)
#   DEMO_OLLAMA_MODEL  Ollama model, used by /ask       (default: qwen3.8:27b)
#   GLASSFISH_KEYSTORE_PASSWORD  password of the GlassFish keystore, needed by the Docling module (default: changeit)
#
# GlassFish 8 needs JDK 21 or higher. It listens on port 8080 like Payara Micro and WildFly, so stop those first.
# The first run unpacks the GlassFish distribution (target/glassfish-server) through Maven, which downloads it.

set -euo pipefail

cd "$(dirname "$0")"

export RAG_SOURCE_PATH="${RAG_SOURCE_PATH:-$(pwd)/examples/payara-micro/docs}"
export DEMO_OLLAMA_URL="${DEMO_OLLAMA_URL:-http://localhost:11434}"
export DEMO_OLLAMA_MODEL="${DEMO_OLLAMA_MODEL:-qwen3.8:27b}"

WAR="$(pwd)/examples/payara-micro/target/rag-demo.war"
UNPACK_DIR="examples/glassfish/target/glassfish-server"

if [[ ! -d "$RAG_SOURCE_PATH" ]]; then
    echo "Document folder not found: $RAG_SOURCE_PATH" >&2
    exit 1
fi

if [[ ! -f "$WAR" ]]; then
    echo "Building the project..."
    mvn -q clean package
fi

# "|| true" matters: before the first unpack the directory does not exist, find fails, and set -e would end the script silently
find_asadmin() { find "$UNPACK_DIR" -type f -path '*/bin/asadmin' 2>/dev/null | head -n 1 || true; }

ASADMIN="$(find_asadmin)"
if [[ -z "$ASADMIN" ]]; then
    echo "Unpacking GlassFish..."
    mvn -f examples/glassfish/pom.xml dependency:unpack
    ASADMIN="$(find_asadmin)"
fi

if [[ -z "$ASADMIN" ]]; then
    echo "asadmin not found below $UNPACK_DIR" >&2
    exit 1
fi

ASADMIN="$(cd "$(dirname "$ASADMIN")" && pwd)/asadmin"
GF_HOME="$(dirname "$(dirname "$ASADMIN")")"
LOG="$GF_HOME/glassfish/domains/domain1/logs/server.log"

cleanup() { "$ASADMIN" stop-domain domain1 >/dev/null 2>&1 || true; }
trap cleanup EXIT
trap 'exit 130' INT TERM

# A domain left over from an earlier run would keep the old environment variables
"$ASADMIN" stop-domain domain1 >/dev/null 2>&1 || true

# GlassFish sets javax.net.ssl.keyStore but no password. Java then fails to build its default SSLContext ("password is null"), which
# the Docling client does when it is created. The password of the GlassFish keystore is "changeit" unless you changed the master password.
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:-} -Djavax.net.ssl.keyStorePassword=${GLASSFISH_KEYSTORE_PASSWORD:-changeit}"

echo "Starting GlassFish..."
"$ASADMIN" start-domain domain1

echo "Deploying the demo..."
"$ASADMIN" deploy --force=true --name rag-demo --contextroot rag-demo "$WAR"

echo "RAG_SOURCE_PATH=$RAG_SOURCE_PATH"
echo "Try: curl \"http://localhost:8080/rag-demo/api/rag/search?q=opening+hours\""
echo "     curl -G \"http://localhost:8080/rag-demo/api/rag/ask\" --data-urlencode \"q=Can I feed the ducks bread?\""
echo "Server log: $LOG (following it now, Ctrl+C stops GlassFish)"

tail -n 50 -f "$LOG"
