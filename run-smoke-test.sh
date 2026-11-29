#!/usr/bin/env bash
# Starts one of the demo servers in the background, waits until it answers, runs RagSmokeTest against it and stops it again.
#
# Usage:   ./run-smoke-test.sh payara|liberty|wildfly|glassfish
# Options (environment variables):
#   RAG_TEST_ASK=true   also run the /ask test (needs Ollama and the model from DEMO_OLLAMA_MODEL)
#   RAG_TEST_PDF=true   also run the PDF test (build the WAR with "mvn clean package -Ppdf" first, the script only builds if there is no WAR)
#   RAG_TEST_WORD=true  also run the Word, Excel and PowerPoint tests (build the WAR with "mvn clean package -Pword" first)
#   RAG_TEST_DOCLING=true  also run the image (OCR) test. Needs a WAR built with "mvn clean package -Pdocling", a running docling-serve and RAG_DOCLING_URL
#                       (for example http://localhost:5001), which the server inherits from this script
#   WAIT_SECONDS=600    how long to wait for the server (default 600, the first Liberty and WildFly run downloads a lot)
#   PAYARA_MICRO_JAR    for "payara", or set PAYARA_HOME (see start-payara.sh)
#
# The server output goes to target/smoke-<server>.log. Ports: payara 8080, liberty 9080, wildfly 8080, glassfish 8080 (stop other servers first).

set -euo pipefail

cd "$(dirname "$0")"

SERVER="${1:-}"
case "$SERVER" in
    payara)  START="./start-payara.sh";  PORT=8080 ;;
    liberty) START="./start-liberty.sh";  PORT=9080 ;;
    wildfly) START="./start-wildfly.sh";  PORT=8080 ;;
    glassfish) START="./start-glassfish.sh"; PORT=8080 ;;
    *) echo "Usage: $0 payara|liberty|wildfly|glassfish" >&2; exit 2 ;;
esac

WAIT_SECONDS="${WAIT_SECONDS:-600}"
BASE_URL="http://localhost:$PORT/rag-demo"
LOG="target/smoke-$SERVER.log"

mkdir -p target

# A WAR built without -Ppdf / -Pword does not contain the parser libraries, the matching tests would wait for minutes and then fail.
# The start scripts only build a WAR if none exists, so check it here (skipped if there is no WAR yet, it is built without profiles then).
DEMO_WAR="examples/payara-micro/target/rag-demo.war"
if [[ -f "$DEMO_WAR" ]]; then
    if [[ "${RAG_TEST_PDF:-false}" == "true" ]] && ! unzip -l "$DEMO_WAR" | grep -qi "pdfbox"; then
        echo "RAG_TEST_PDF=true, but $DEMO_WAR has no PDFBox. Build it with: mvn clean package -Ppdf" >&2
        exit 1
    fi
    if [[ "${RAG_TEST_WORD:-false}" == "true" ]] && ! unzip -l "$DEMO_WAR" | grep -qi "poi"; then
        echo "RAG_TEST_WORD=true, but $DEMO_WAR has no Apache POI. Build it with: mvn clean package -Pword" >&2
        exit 1
    fi
    if [[ "${RAG_TEST_DOCLING:-false}" == "true" ]] && ! unzip -l "$DEMO_WAR" | grep -qi "docling"; then
        echo "RAG_TEST_DOCLING=true, but $DEMO_WAR has no Docling module. Build it with: mvn clean package -Pdocling" >&2
        exit 1
    fi
fi

if [[ "${RAG_TEST_DOCLING:-false}" == "true" ]]; then
    if [[ -z "${RAG_DOCLING_URL:-}" ]]; then
        echo "RAG_TEST_DOCLING=true needs RAG_DOCLING_URL, for example http://localhost:5001" >&2
        exit 1
    fi
    if ! curl -sf -o /dev/null "$RAG_DOCLING_URL/health"; then
        echo "docling-serve does not answer on $RAG_DOCLING_URL/health. Start it with: docker run -p 5001:5001 quay.io/docling-project/docling-serve" >&2
        exit 1
    fi
    export RAG_DOCLING_URL
fi

if curl -s -o /dev/null "http://localhost:$PORT/"; then
    echo "Something is already listening on port $PORT, stop it first." >&2
    exit 1
fi

# Job control gives the background job its own process group, so that the whole server can be stopped later
set -m
"$START" > "$LOG" 2>&1 &
SERVER_PID=$!

stop_server() {
    kill -- "-$SERVER_PID" 2>/dev/null || kill "$SERVER_PID" 2>/dev/null || true
    wait "$SERVER_PID" 2>/dev/null || true
}
trap stop_server EXIT

echo "Waiting for $SERVER on $BASE_URL (log: $LOG)..."
READY=false
for ((second = 0; second < WAIT_SECONDS; second += 3)); do
    if ! kill -0 "$SERVER_PID" 2>/dev/null; then
        echo "The server stopped unexpectedly, last log lines:" >&2
        tail -n 30 "$LOG" >&2
        exit 1
    fi
    if curl -sf -o /dev/null "$BASE_URL/api/rag/search?q=ping"; then READY=true; break; fi
    sleep 3
done

if [[ "$READY" != "true" ]]; then
    echo "Timed out after ${WAIT_SECONDS}s, last log lines:" >&2
    tail -n 30 "$LOG" >&2
    exit 1
fi

echo "Server is up, running the smoke test..."
TEST_OPTIONS=()
if [[ "${RAG_TEST_ASK:-false}" == "true" ]]; then TEST_OPTIONS+=("-Drag.test.ask=true"); fi
if [[ "${RAG_TEST_PDF:-false}" == "true" ]]; then TEST_OPTIONS+=("-Drag.test.pdf=true"); fi
if [[ "${RAG_TEST_WORD:-false}" == "true" ]]; then TEST_OPTIONS+=("-Drag.test.word=true"); fi
if [[ "${RAG_TEST_DOCLING:-false}" == "true" ]]; then TEST_OPTIONS+=("-Drag.test.docling=true"); fi

# -am builds the library modules in the same run, so nothing has to be installed into the local repository.
# "${arr[@]+...}" keeps an empty array working on the old bash 3.2 of macOS together with set -u.
mvn -q -pl examples/payara-micro -am test "-Drag.base-url=$BASE_URL" ${TEST_OPTIONS[@]+"${TEST_OPTIONS[@]}"}
echo "Smoke test passed on $SERVER"
