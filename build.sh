#!/bin/bash
set -e
export JAVA_HOME=/tmp/jdk17
export PATH=$JAVA_HOME/bin:$PATH
SDK=/tmp/sdk
BT=$(ls -d $SDK/build-tools/*)
ANDROID_JAR=$SDK/platforms/android-35/android.jar
P=/tmp/app/vdl
B=/tmp/app/build
rm -rf $B && mkdir -p $B/gen $B/classes $B/dex
cd $P
$BT/aapt2 compile --dir res -o $B/res.zip
$BT/aapt2 link -o $B/base.apk -I $ANDROID_JAR --manifest AndroidManifest.xml -R $B/res.zip \
  -A assets --java $B/gen --auto-add-overlay --min-sdk-version 24 --target-sdk-version 35 \
  --version-code 1 --version-name 1.0.0
find src $B/gen -name "*.java" > $B/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -nowarn -bootclasspath $ANDROID_JAR -cp $ANDROID_JAR \
  -d $B/classes @$B/sources.txt 2>&1 | grep -v "bootstrap class path" || true
if [ ! -f $B/classes/com/zaid/vdl/MainActivity.class ]; then echo "COMPILE FAILED"; exit 1; fi
find $B/classes -name "*.class" > $B/classes.txt
$BT/d8 --lib $ANDROID_JAR --min-api 24 --output $B/dex $(cat $B/classes.txt)
cd $B/dex && zip -q -j $B/base.apk classes.dex && cd $B
$BT/zipalign -f 4 $B/base.apk $B/aligned.apk
$BT/apksigner sign --ks /tmp/app/keys/vdl.jks --ks-pass pass:vdlpass2026 --key-pass pass:vdlpass2026 \
  --out $B/app-release.apk $B/aligned.apk
$BT/apksigner verify --print-certs $B/app-release.apk | head -3
ls -la $B/app-release.apk
