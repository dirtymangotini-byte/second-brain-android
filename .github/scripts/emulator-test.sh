#!/usr/bin/env bash
# Runs on the KVM emulator started by reactivecircus/android-emulator-runner.
# Installs the debug APK built in the build job and runs the on-device Compose journey.
set +e
APK=$(ls apk/second-brain-*-debug.apk | head -1)
echo "APK=$APK"
if [ -z "$APK" ]; then
  echo "No APK was found in apk/"
  exit 1
fi
ls -l "$APK"
adb install -r "$APK"
echo "adb install rc=$?"
gradle connectedDebugAndroidTest --no-daemon --console=plain 2>&1 | tee /tmp/ui.log
rc=${PIPESTATUS[0]}
if [ "$rc" -ne 0 ]; then
  echo "=== failure excerpt ==="
  grep -E "FAILED|Assertion|Exception|Error|expected|Could not|tests completed" /tmp/ui.log | tail -30
  grep -h -A30 "<failure" app/build/outputs/androidTest-results/connected/debug/*.xml 2>/dev/null | head -60
fi
exit "$rc"
