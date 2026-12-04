#!/usr/bin/env bash
# Offline synthetic corpus export. This does not seed the live DB or train a model.
set -euo pipefail
repo_dir="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
row_count="${1:-100000000}"
output_path="${2:-$repo_dir/.local/ai-training/eshop-$row_count.jsonl.gz}"
class_dir="$(mktemp -d)"
trap 'rm -rf -- "$class_dir"' EXIT
java_bin="${JAVA_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}/bin"
"$java_bin/javac" -d "$class_dir" \
  "$repo_dir/ai-service/src/main/java/com/example/eshop/ai/seed/AiTrainingSeedData.java" \
  "$repo_dir/ai-service/src/main/java/com/example/eshop/ai/seed/AiTrainingDataExporter.java"
"$java_bin/java" -Xmx256m -cp "$class_dir" \
  com.example.eshop.ai.seed.AiTrainingDataExporter "$output_path" "$row_count"
