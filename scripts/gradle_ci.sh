#!/bin/bash
# Runs gradlew on CI. Starts again only when a library could not be downloaded, never after a failed test.
for try in 1 2 3 4 5 6; do
  ./gradlew "$@" --console=plain 2>&1 | tee /tmp/gradle_ci.txt
  code=${PIPESTATUS[0]}
  [ "$code" = 0 ] && exit 0
  grep -qE "status code (429|5[0-9][0-9])|could not resolve plugin artifact|Could not (GET|HEAD) " /tmp/gradle_ci.txt || exit "$code"
  echo "A download failed, try $try. Waiting."
  sleep $((30 * try))
done
exit 1
