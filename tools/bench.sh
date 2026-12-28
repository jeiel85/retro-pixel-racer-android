#!/bin/bash
# tools/bench.sh bots|crashes [round|all] [level] [ride] : builds, then lets hands of different skill race (desktop/.../Bench.kt).
cd "$(dirname "$0")/.." || exit 1
./gradlew --offline :desktop:path -q 2>&1 | grep -v '^$' | grep -v '^w:' | head -30
java -Xmx400m -cp "$(cat desktop/build/classpath.txt)" com.jeiel85.retropixelracer.DesktopKt "${@:-bots}"
