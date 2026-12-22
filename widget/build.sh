#!/usr/bin/env bash
# 나의 일상 위젯 APK 만들기.  사용법: widget/build.sh 1.12
#  - 버전 이름은 웹앱 버전(V1.xx)과 맞추고, 버전 코드는 소수점 뒤 숫자예요 (1.12 → 12)
#  - 필요한 것: apt install aapt apksigner zipalign dalvik-exchange, JDK 11 이상
#  - 서명 키: 저장소에 올리지 않아요. MYDAY_KEYS 폴더의 release.jks / password.txt
set -euo pipefail
cd "$(dirname "$0")"
NAME=${1:?버전을 적어 주세요 (예: 1.12)}; CODE=${NAME#*.}
KEYS=${MYDAY_KEYS:-/mnt/project-files/widget-signing}
SDK=14-robolectric-10818077   # 안드로이드 14 프레임워크 (Maven Central). 데비안 aapt2가 읽을 수 있는 가장 최신
JAR=${ANDROID_JAR:-$HOME/tools/android.jar}
[ -f "$JAR" ] || { mkdir -p "$(dirname "$JAR")"; curl -fsSL -o "$JAR" "https://repo1.maven.org/maven2/org/robolectric/android-all/$SDK/android-all-$SDK.jar"; }
cfg() { sed -n "s/.*$1[^\"]*\"\([^\"]*\)\".*/\1/p" ../firebase-config.js | head -1; }

rm -rf build; mkdir -p build/gen build/classes
cat > build/gen/Config.java <<J
package io.github.hanjinsung97hue.mydaywidget;
/** build.sh가 firebase-config.js를 읽어서 만들어요 */
final class Config {
    static final int VERSION_CODE = $CODE;
    static final String VERSION_NAME = "V$NAME";
    static final String API_KEY = "$(cfg apiKey)", PROJECT_ID = "$(cfg projectId)", OWNER_EMAIL = "$(cfg ownerEmail)";
    static final String APP_URL = "https://$(cfg projectId).web.app/";
    static final String[] APP_URLS = {APP_URL, "https://$(cfg projectId).firebaseapp.com/", "https://hanjinsung97-hue.github.io/myday/"};
    static final String UPDATE_URL = "https://raw.githubusercontent.com/hanjinsung97-hue/myday/main/widget/dist/";
}
J
aapt2 compile --dir res -o build/res.zip
aapt2 link -I "$JAR" --manifest AndroidManifest.xml --java build/gen -o build/base.apk \
  --min-sdk-version 26 --target-sdk-version 35 --version-code "$CODE" --version-name "V$NAME" build/res.zip
javac -nowarn -Xlint:-options -encoding UTF-8 --release 8 -cp "$JAR" -d build/classes \
  $(find build/gen src -name '*.java')
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && cp base.apk app.apk && zip -q app.apk classes.dex)
zipalign -f -p 4 build/app.apk build/aligned.apk
mkdir -p dist
apksigner sign --ks "$KEYS/release.jks" --ks-pass "file:$KEYS/password.txt" --out dist/myday-widget.apk build/aligned.apk
rm -f dist/*.idsig
apksigner verify --min-sdk-version 26 dist/myday-widget.apk
printf '{"versionCode":%s,"versionName":"V%s","sha256":"%s"}\n' "$CODE" "$NAME" "$(sha256sum dist/myday-widget.apk | cut -d' ' -f1)" > dist/latest.json
cat dist/latest.json; ls -la dist
