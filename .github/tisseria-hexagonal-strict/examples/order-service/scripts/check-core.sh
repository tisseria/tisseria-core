#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
files=(); while IFS= read -r file; do files+=("$file"); done < <(find src/main/kotlin -name '*.kt' | grep -E '/(domain|application)/'; find src/test/kotlin -name '*.kt' | grep -E '/(inmemory|tester/unit|testutil|tester/OrderServiceTester)')
kotlinc "${files[@]}" scripts/Smoke.kt -include-runtime -d "$tmp/core.jar"
java -jar "$tmp/core.jar"
