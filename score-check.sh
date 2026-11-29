#!/usr/bin/env bash
# Prints the similarity scores of /search-scored for relevant and irrelevant questions, so that a sensible
# rag.min-score can be picked: it should be below the scores of the relevant hits and above the irrelevant ones.
#
# Usage:   ./score-check.sh [base-url]        (default: http://localhost:8080/rag-demo, Liberty: http://localhost:9080/rag-demo)
# Run it while the demo is running without rag.min-score, then restart with e.g. RAG_MIN_SCORE=0.5.

set -euo pipefail

BASE_URL="${1:-http://localhost:8080/rag-demo}"

RELEVANT=("opening hours" "Can I feed the ducks bread?" "On which day does the vet visit?" "How much does an annual pass cost?")
IRRELEVANT=("How do I bake sourdough bread?" "What is the capital of Australia?" "Explain quantum entanglement")

show() {
    echo "== $1"
    curl -s -G "$BASE_URL/api/rag/search-scored" --data-urlencode "q=$1" | python3 -c '
import json, sys
for item in json.load(sys.stdin):
    score = item.get("score")
    text = item.get("text", "").replace("\n", " ")
    print("  %s  %s" % (("%.3f" % score) if score is not None else " n/a ", text[:70]))
'
}

echo "##### RELEVANT questions (these scores should survive the threshold)"
for question in "${RELEVANT[@]}"; do show "$question"; done

echo
echo "##### IRRELEVANT questions (these scores should be filtered out)"
for question in "${IRRELEVANT[@]}"; do show "$question"; done
