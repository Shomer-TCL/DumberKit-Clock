#!/usr/bin/env bash
set -euo pipefail
trap 'echo "android-e2e.sh: line $LINENO failed: $BASH_COMMAND" >&2' ERR

# Use a fresh, non-Google AOSP device. Do not point this check at a physical phone.
image='system-images;android-30;default;x86_64'
sdkmanager 'emulator' "$image"
echo no | avdmanager create avd --name shomer-e2e --package "$image" --device pixel_2 --force
# Runner disks vary (4-7 GB free) and the emulator needs about 7.4 GB for its default
# data partition; drop preinstalled toolchains this job never uses.
sudo rm -rf /usr/share/dotnet /opt/ghc /usr/local/.ghcup /usr/local/share/boost "$AGENT_TOOLSDIRECTORY/CodeQL"; df -h /
test -c /dev/kvm
sudo chgrp "$(id -gn)" /dev/kvm
sudo chmod g+rw /dev/kvm

export ANDROID_SERIAL=emulator-5554
emulator -avd shomer-e2e -port 5554 -accel on -no-window -no-audio -no-boot-anim \
  -gpu swiftshader_indirect -memory 2048 -no-snapshot -wipe-data >"$RUNNER_TEMP/emulator.log" 2>&1 &
emulator_pid=$!
diagnostics() {
  status=$?
  trap - EXIT
  if [[ $status != 0 ]]; then
    tail -n 100 "$RUNNER_TEMP/emulator.log" >&2 || true
    timeout 10s adb logcat -d -t 200 AndroidRuntime:E '*:S' >&2 || true
  fi
  kill "$emulator_pid" 2>/dev/null || true
  exit "$status"
}
trap diagnostics EXIT

timeout 180s adb wait-for-device
for ((try=0; try<120; try++)); do
  if [[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]]; then
    break
  fi
  sleep 2
done
[[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]]
[[ $(adb shell getprop ro.build.version.sdk | tr -d '\r') == 30 ]]
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell wm size 240x320
adb shell wm density 160
for setting in window_animation_scale transition_animation_scale animator_duration_scale; do
  adb shell settings put global "$setting" 0
done

shopt -s nullglob
# The unsigned release was built and aligned exactly once. This is the same
# payload, with a temporary run-local signature solely for emulator installation.
test -s .ci-inputs/clock-release-test-signed.apk
python3 tools/ci/verify-apk-payload.py .ci-inputs/clock-release-aligned-unsigned.apk .ci-inputs/clock-release-test-signed.apk --compare-manifest .ci-inputs/release-payload-sha256.json
adb install -g .ci-inputs/clock-release-test-signed.apk
# The clock screen redraws every second, so "uiautomator dump" never sees the idle second
# it waits for and writes nothing. Build a small dumper that reads the screen through the
# same uiautomator classes without that wait.
if [[ -f .ci-inputs/shomerdump.jar ]]; then
  adb push .ci-inputs/shomerdump.jar /data/local/tmp/shomerdump.jar
else
build_tools=$(ls -d "$ANDROID_HOME"/build-tools/*/ | sort -V | tail -1)
dump_out="$RUNNER_TEMP/shomerdump"
mkdir -p "$dump_out"
javac -source 11 -target 11 -nowarn -cp "$ANDROID_HOME/platforms/android-36/android.jar" \
  -d "$dump_out" tools/ci/ShomerDump.java
"$build_tools/d8" --min-api 30 --lib "$ANDROID_HOME/platforms/android-36/android.jar" \
  --output "$dump_out/shomerdump.jar" "$dump_out/ShomerDump.class"
adb push "$dump_out/shomerdump.jar" /data/local/tmp/shomerdump.jar
fi
python3 tools/ci/android_smoke.py
