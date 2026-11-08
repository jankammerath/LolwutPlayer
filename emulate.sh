#!/usr/bin/env bash
# Builds LolwutPlayer, boots the Polestar 4 AVD (if not running), installs and launches the app.
set -euo pipefail

AVD_NAME="Polestar_4"
APP_ID="com.kammerath.LolwutPlayer"
APK="app/build/outputs/apk/debug/app-debug.apk"
BOOT_TIMEOUT=300

usage() {
    cat <<EOF
Usage: $(basename "$0") [options]

Options:
  --no-build    Skip the Gradle build and install the existing APK
  --drive       Simulate driving (gear D, 50 km/h) after launch
  --park        Simulate parking (gear P, 0 km/h) after launch
  --cold        Cold boot the emulator (ignore snapshots)
  --logcat      Follow the app's logcat after launch
  -h, --help    Show this help
EOF
}

BUILD=1 DRIVE="" COLD=0 LOGCAT=0
while [[ $# -gt 0 ]]; do
    case "$1" in
        --no-build) BUILD=0 ;;
        --drive) DRIVE="drive" ;;
        --park) DRIVE="park" ;;
        --cold) COLD=1 ;;
        --logcat) LOGCAT=1 ;;
        -h|--help) usage; exit 0 ;;
        *) echo "Unknown option: $1" >&2; usage >&2; exit 1 ;;
    esac
    shift
done

cd "$(dirname "$0")"

log() { printf '\033[1;35m==>\033[0m %s\n' "$*"; }
die() { printf '\033[1;31mError:\033[0m %s\n' "$*" >&2; exit 1; }

SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK" && -f local.properties ]]; then
    SDK="$(sed -n 's/^sdk\.dir=//p' local.properties)"
fi
SDK="${SDK:-$HOME/Library/Android/sdk}"
[[ -d "$SDK" ]] || die "Android SDK not found. Set ANDROID_HOME."
ADB="$SDK/platform-tools/adb"
EMULATOR="$SDK/emulator/emulator"
[[ -x "$ADB" ]] || die "adb not found at $ADB"
[[ -x "$EMULATOR" ]] || die "emulator not found at $EMULATOR"
"$EMULATOR" -list-avds | grep -qx "$AVD_NAME" || die "AVD '$AVD_NAME' not found. Create it in Android Studio's Device Manager."

# Gradle 8.13 needs JDK 17–21; prefer Android Studio's bundled JBR over newer system JDKs.
java_major() {
    local v
    v="$("$1/bin/java" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1)"
    echo "${v:-0}"
}
if [[ -z "${JAVA_HOME:-}" ]] || ! (( $(java_major "$JAVA_HOME") >= 17 && $(java_major "$JAVA_HOME") <= 21 )); then
    for candidate in \
        "/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
        "$(/usr/libexec/java_home -v 21 2>/dev/null || true)" \
        "$(/usr/libexec/java_home -v 17 2>/dev/null || true)"; do
        if [[ -n "$candidate" && -x "$candidate/bin/java" ]]; then
            export JAVA_HOME="$candidate"
            break
        fi
    done
fi

if (( BUILD )); then
    log "Building debug APK (JAVA_HOME=${JAVA_HOME:-system})"
    ./gradlew assembleDebug
fi
[[ -f "$APK" ]] || die "APK not found at $APK. Run without --no-build."

find_serial() {
    local serial
    for serial in $("$ADB" devices | awk '/^emulator-[0-9]+\tdevice$/ {print $1}'); do
        if [[ "$("$ADB" -s "$serial" emu avd name 2>/dev/null | head -1 | tr -d '\r')" == "$AVD_NAME" ]]; then
            echo "$serial"
            return 0
        fi
    done
    return 1
}

"$ADB" start-server >/dev/null
if SERIAL="$(find_serial)"; then
    log "Using running $AVD_NAME emulator ($SERIAL)"
else
    log "Starting $AVD_NAME emulator"
    EMU_ARGS=(-avd "$AVD_NAME" -no-snapshot-save)
    (( COLD )) && EMU_ARGS+=(-no-snapshot-load)
    EMU_LOG="${TMPDIR:-/tmp}/lolwut-emulator.log"
    nohup "$EMULATOR" "${EMU_ARGS[@]}" >"$EMU_LOG" 2>&1 &
    EMU_PID=$!

    SECONDS=0
    until SERIAL="$(find_serial)"; do
        kill -0 "$EMU_PID" 2>/dev/null || die "Emulator exited. See $EMU_LOG"
        (( SECONDS < BOOT_TIMEOUT )) || die "Timed out waiting for emulator. See $EMU_LOG"
        sleep 2
    done
    log "Waiting for $SERIAL to finish booting"
    until [[ "$("$ADB" -s "$SERIAL" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" == "1" ]]; do
        (( SECONDS < BOOT_TIMEOUT )) || die "Timed out waiting for boot. See $EMU_LOG"
        sleep 2
    done
fi
adb_s() { "$ADB" -s "$SERIAL" "$@"; }

log "Installing $APK"
adb_s install -r "$APK" >/dev/null

log "Launching $APP_ID"
adb_s shell am start -n "$APP_ID/.MainActivity" >/dev/null

case "$DRIVE" in
    drive)
        log "Simulating driving: gear D, 50 km/h"
        adb_s shell cmd car_service inject-vhal-event 0x11400400 8 >/dev/null   # GEAR_SELECTION = DRIVE
        adb_s shell cmd car_service inject-vhal-event 0x11600207 14 >/dev/null  # PERF_VEHICLE_SPEED (m/s)
        ;;
    park)
        log "Simulating parking: gear P, 0 km/h"
        adb_s shell cmd car_service inject-vhal-event 0x11600207 0 >/dev/null
        adb_s shell cmd car_service inject-vhal-event 0x11400400 4 >/dev/null   # GEAR_SELECTION = PARK
        ;;
esac

log "Done. App is running on $SERIAL"

if (( LOGCAT )); then
    PID="$(adb_s shell pidof "$APP_ID" | tr -d '\r')"
    [[ -n "$PID" ]] || die "App process not found"
    log "Following logcat (Ctrl+C to stop)"
    adb_s logcat --pid="$PID"
fi
