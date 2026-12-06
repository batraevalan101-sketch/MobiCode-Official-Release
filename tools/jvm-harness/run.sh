#!/bin/sh
# Runs the pure-JVM unit tests WITHOUT Gradle/Android (useful where Google Maven is unreachable).
# Needs: JDK 17+, a kotlinc distribution (KOTLINC_HOME), junit4 + hamcrest-core jars, an org.json jar.
#   KOTLINC_HOME=/opt/kotlinc JUNIT_JAR=/usr/share/java/junit4.jar HAMCREST_JAR=/usr/share/java/hamcrest-core.jar \
#   JSON_JAR=/usr/share/java/json-latest.jar sh tools/jvm-harness/run.sh
# Llm.kt here is a HttpURLConnection double of app/.../Llm.kt (same public API, OkHttp-free); the real OkHttp client is NOT exercised.
# JsonShim.kt only matters for very old org.json jars that lack JSONArray.remove(int) (Android and org.json >= 2013 have it).
set -e
: "${KOTLINC_HOME:?}"; : "${JUNIT_JAR:?}"; : "${HAMCREST_JAR:?}"; : "${JSON_JAR:?}"
HERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$HERE/../.."; M="$ROOT/app/src/main/java/com/mobicode/agent"; T="$ROOT/app/src/test/java/com/mobicode/agent"
OUT="$(mktemp -d)"
CP="$KOTLINC_HOME/lib/kotlin-stdlib.jar:$KOTLINC_HOME/lib/kotlinx-coroutines-core-jvm.jar:$JSON_JAR:$JUNIT_JAR:$HAMCREST_JAR"
SHIM=""; if ! unzip -l "$JSON_JAR" >/dev/null 2>&1 || [ -n "$USE_JSON_SHIM" ]; then SHIM="$HERE/JsonShim.kt"; fi
"$KOTLINC_HOME/bin/kotlinc" -jvm-target 17 -nowarn -cp "$CP" -d "$OUT" "$HERE/Llm.kt" $SHIM \
  "$M/Msg.kt" "$M/Tools.kt" "$M/Agent.kt" "$M"/chats/*.kt "$M"/memory/*.kt "$M/features/SettingsStore.kt" "$M/features/Features.kt" \
  "$M/ui/Strings.kt" "$M/ui/components/MarkdownParser.kt" "$T"/*.kt
CLASSES=$(cd "$OUT" && find . -name '*Test.class' | sed 's|^\./||; s|\.class$||; s|/|.|g' | grep -v '\$' | sort | tr '\n' ' ')
java -cp "$OUT:$CP" org.junit.runner.JUnitCore $CLASSES
