#!/bin/bash
# Builds ArtFrame.apk. Needs: aapt, dalvik-exchange, apksigner, zipalign, a JDK and the Android 23 platform jar.
# The first run makes your own signing key, sign.keystore. Keep it private and keep it: updates only install over the app when signed with the same key.
set -e
cd "$(dirname "$0")"
J=/usr/lib/android-sdk/platforms/android-23/android.jar
rm -rf out; mkdir -p out/classes
[ -f sign.keystore ] || keytool -genkeypair -keystore sign.keystore -storepass artframe -keypass artframe -alias artframe -keyalg RSA -keysize 2048 -validity 20000 -dname "CN=Art Frame" 2>/dev/null
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath $J -d out/classes $(find src -name '*.java')
dalvik-exchange --dex --min-sdk-version=21 --output=out/classes.dex out/classes
aapt package -f -M AndroidManifest.xml -S res -A assets -I $J -F out/raw.apk
(cd out && aapt add raw.apk classes.dex >/dev/null)
zipalign -f 4 out/raw.apk out/aligned.apk
apksigner sign --ks sign.keystore --ks-pass pass:artframe --min-sdk-version 21 --out ArtFrame.apk out/aligned.apk
ls -l ArtFrame.apk
