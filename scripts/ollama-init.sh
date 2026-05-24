#!/bin/sh
set -eu

OLLAMA_HOST="${OLLAMA_HOST:-http://ollama:11434}"
OLLAMA_MODEL="${OLLAMA_MODEL:-qwen2.5:7b}"
EMBED_MODEL="${OLLAMA_EMBED_MODEL:-nomic-embed-text}"

printf "Waiting for Ollama at %s\n" "$OLLAMA_HOST"
until wget -q -O /dev/null "$OLLAMA_HOST/api/tags"; do
  sleep 2
done

printf "Pulling chat model %s\n" "$OLLAMA_MODEL"
wget -q -O - --post-data="{\"name\":\"$OLLAMA_MODEL\"}" --header="Content-Type: application/json" "$OLLAMA_HOST/api/pull" >/dev/null

printf "Pulling embedding model %s\n" "$EMBED_MODEL"
wget -q -O - --post-data="{\"name\":\"$EMBED_MODEL\"}" --header="Content-Type: application/json" "$OLLAMA_HOST/api/pull" >/dev/null

printf "Model bootstrap complete\n"
