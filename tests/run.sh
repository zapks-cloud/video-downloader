#!/bin/bash
# بوابة الإقلاع: تشغيل التطبيق على JVM (Robolectric) قبل أي نشر.
# الاستخدام: ./run.sh /downloads/VideoDownloader-1.2.1.apk
set -e
APK=${1:?usage: run.sh path/to/app.apk}
JAVA=/tmp/jdk17/bin/java
JAVAC=/tmp/jdk17/bin/javac
AJ=$(ls /tmp/sdk/platforms/*/android.jar | head -1)
CLASSES=${CLASSES:-/tmp/app/build/classes}
OUT=/tmp/vdl-test-run
rm -rf $OUT && mkdir -p $OUT/com/android/tools $OUT/ea
cat > $OUT/com/android/tools/test_config.properties <<EOF
android_merged_manifest=/tmp/app/vdl/AndroidManifest.xml
android_merged_resources=$APK
android_merged_assets=$OUT/ea/assets
android_resource_apk=$APK
android_custom_package=com.zaid.vdl
EOF
unzip -o -q "$APK" "assets/*" -d $OUT/ea 2>/dev/null || true
$JAVAC -encoding UTF-8 -nowarn -cp "/tmp/rlib/*:$CLASSES:$AJ" -d $OUT /downloads/vdl-tests/Test*.java
$JAVA -cp "$OUT:$CLASSES:/tmp/rlib/*:$AJ" \
  -Drobolectric.offline=true -Drobolectric.dependency.dir=/tmp/rlib-android \
  org.junit.runner.JUnitCore TestLaunch TestMore TestExt TestPlayer TestSites
