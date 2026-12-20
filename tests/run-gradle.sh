#!/bin/bash
# بوابة الإقلاع لبناء Gradle (1.4.0+): يضيف أصناف المشروع وR وchaquopy_java
set -e
CL=/tmp/app/proj/app/build/intermediates/javac/release/compileReleaseJavaWithJavac/classes
RJ=$(find /tmp/app/proj/app/build -name "R.jar" | head -1)
CJ=$(find /home/sandbox/.gradle -name "chaquopy_java-*.jar" | head -1)
CLASSES="$CL:$RJ:$CJ" exec /downloads/vdl-tests/run.sh "$@"
