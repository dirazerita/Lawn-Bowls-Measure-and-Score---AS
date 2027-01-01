#!/bin/bash
# Runs gradlew on CI. Starts again only when Maven Central answered "too many requests", never after a failed test.
for try in 1 2 3 4 5 6; do
  ./gradlew "$@" --console=plain 2>&1 | tee /tmp/gradle_ci.txt
  code=${PIPESTATUS[0]}
  [ "$code" = 0 ] && exit 0
  grep -q "status code 429" /tmp/gradle_ci.txt || exit "$code"
  echo "Maven Central is busy, try $try. Waiting."
  sleep $((30 * try))
done
exit 1
