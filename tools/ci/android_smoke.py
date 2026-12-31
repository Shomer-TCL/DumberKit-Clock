"""Black-box Android 11 smoke on the ephemeral CI device, not a handset."""
import os
import datetime
import struct
import zlib
from pathlib import Path
import re
import subprocess
import traceback
import time
import xml.etree.ElementTree as ET

PACKAGE = "com.shomer.clock"
DUMP_PATH = "/data/local/tmp/shomer-e2e.xml"
assert os.environ.get("ANDROID_SERIAL") == "emulator-5554"


def adb(*args):
    return subprocess.check_output(("adb", *args), text=True, timeout=25).strip()


def shell(*args):
    return adb("shell", *args)


def start(*args):
    output = shell("am", "start", "-W", *args)
    assert "Status: ok" in output and "Error:" not in output, output


def start_silent_platform_command(*args):
    # SKIP_UI resolves to an Activity that may finish without drawing a window.
    # Android's -W draw-wait can then hang, even after the command was delivered.
    # Observe actual uniquely labeled state/expiry instead of a draw-wait result.
    assert "--ez" in args and "android.intent.extra.alarm.SKIP_UI" in args and "true" in args
    output = shell("am", "start", *args)
    assert "Starting: Intent" in output and "Error:" not in output and "Exception" not in output, output


def key(name):
    shell("input", "keyevent", "KEYCODE_" + name)


SCREEN = []


def dump_screen():
    # Like "uiautomator dump", minus its wait for an idle screen (see tools/ci/ShomerDump.java).
    if not SCREEN:
        sizes = re.findall(r"(\d+)x(\d+)", shell("wm", "size"))
        SCREEN.extend(sizes[-1])
    return subprocess.run(
        ("adb", "shell", "CLASSPATH=/data/local/tmp/shomerdump.jar:/system/framework/uiautomator.jar "
         "app_process /system/bin ShomerDump " + DUMP_PATH + " " + " ".join(SCREEN) + " 2>&1"),
        text=True, timeout=25, stdout=subprocess.PIPE, stderr=subprocess.STDOUT).stdout.strip()


def snapshot():
    shell("rm", "-f", DUMP_PATH)
    output = dump_screen()
    if "dumped to" not in output:
        raise subprocess.SubprocessError(output)
    return [
        node.attrib for node in ET.fromstring(adb("exec-out", "cat", DUMP_PATH)).iter("node")
        if node.get("package") == PACKAGE
    ]


def resource(nodes, name):
    return [node for node in nodes if node.get("resource-id", "").endswith(":id/" + name)]


def wait_until(what, condition, seconds=30):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            nodes = snapshot()
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(0.4)
            continue
        if condition(nodes):
            return nodes
        time.sleep(0.4)
    try:
        print("resumed:", [line.strip() for line in shell("dumpsys", "activity", "activities").splitlines()
                           if "ResumedActivity" in line][:2])
        shell("rm", "-f", DUMP_PATH)
        print(dump_screen())
        for node in ET.fromstring(adb("exec-out", "cat", DUMP_PATH)).iter("node"):
            if node.get("text") or node.get("resource-id"):
                print("screen:", node.get("package"), node.get("resource-id", "").rsplit("/", 1)[-1],
                      node.get("class", "").rsplit(".", 1)[-1], repr(node.get("text", "")[:60]))
    except Exception as error:
        print("screen not readable:", error)
    raise AssertionError(f"Timed out waiting for {what}")


def launcher():
    # The launcher entries are activity-aliases without CATEGORY_DEFAULT, so an implicit
    # "am start -p" cannot resolve them; ask the package manager for the component instead.
    found = shell("cmd", "package", "resolve-activity", "--brief",
                  "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", PACKAGE)
    components = [line.strip() for line in found.splitlines() if line.strip().startswith(PACKAGE + "/")]
    assert components, "No launcher activity for " + PACKAGE + ":\n" + found
    start("-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", components[-1])


def assert_installed():
    assert shell("pm", "path", PACKAGE).startswith("package:"), f"Missing APK: {PACKAGE}"


def elapsed(nodes):
    rows = resource(nodes, "stopwatch_time")
    return rows[0].get("text", "") if rows else ""


SCREENS = Path(os.environ.get("RUNNER_TEMP", ".")) / "clock-screens"


def screenshot(name):
    SCREENS.mkdir(parents=True, exist_ok=True)
    with (SCREENS / (name + ".png")).open("wb") as out:
        subprocess.run(("adb", "exec-out", "screencap", "-p"), stdout=out, check=True, timeout=20)


def assert_screenshot_palette(name, expected):
    # Standard PNG decoder for 8-bit, non-interlaced Android screencap RGB(A) output.
    png = (SCREENS / (name + ".png")).read_bytes()
    assert png[:8] == b"\x89PNG\r\n\x1a\n"
    cursor, payload = 8, bytearray()
    while cursor < len(png):
        size = struct.unpack_from(">I", png, cursor)[0]
        tag = png[cursor + 4:cursor + 8]
        data = png[cursor + 8:cursor + 8 + size]
        if tag == b"IHDR":
            width, height, depth, kind, _, _, interlace = struct.unpack(">IIBBBBB", data)
            assert (width, height) == (240, 320) and depth == 8 and kind in (2, 6) and interlace == 0
            bpp = 3 if kind == 2 else 4
        elif tag == b"IDAT":
            payload.extend(data)
        cursor += size + 12
    raw = zlib.decompress(payload)
    stride = width * bpp
    prior = bytearray(stride)
    offset = count = 0
    for _ in range(height):
        filter_id = raw[offset]
        row = bytearray(raw[offset + 1:offset + stride + 1])
        offset += stride + 1
        for pos in range(stride):
            left = row[pos - bpp] if pos >= bpp else 0
            up = prior[pos]
            upper_left = prior[pos - bpp] if pos >= bpp else 0
            if filter_id == 1:
                row[pos] = (row[pos] + left) % 256
            elif filter_id == 2:
                row[pos] = (row[pos] + up) % 256
            elif filter_id == 3:
                row[pos] = (row[pos] + (left + up) // 2) % 256
            elif filter_id == 4:
                p = left + up - upper_left
                pa, pb, pc = abs(p-left), abs(p-up), abs(p-upper_left)
                predictor = left if pa <= pb and pa <= pc else up if pb <= pc else upper_left
                row[pos] = (row[pos] + predictor) % 256
            else:
                assert filter_id == 0
        count += sum(tuple(row[i:i+3]) == expected for i in range(0, stride, bpp))
        prior = row
    assert count > 1000, (name, expected, count)
    print("Palette verified", name, expected, count)



def by_text(nodes, text):
    return [node for node in nodes if node.get("text", "").strip().lower() == text.lower()]


def rect(node):
    coords = tuple(map(int, re.findall(r"-?\d+", node.get("bounds", ""))))
    return coords if len(coords) == 4 else (0, 0, 0, 0)


def contains(outer, inner):
    a, b, c, d = rect(outer)
    e, f, g, h = rect(inner)
    return c > a and d > b and a <= e < g <= c and b <= f < h <= d


def focus_matches(nodes, targets):
    return any(
        (node.get("focused") == "true" or node.get("selected") == "true")
        and (node in targets or any(contains(node, target) and rect(node)[3] - rect(node)[1] <= 80 for target in targets))
        for node in nodes
    )


def move_to(what, selector, limit=18):
    # Traverse actual focus, not coordinate taps; reverse if already below the target.
    for direction in ("DPAD_DOWN", "DPAD_UP"):
        for _ in range(limit):
            nodes = snapshot()
            if focus_matches(nodes, selector(nodes)):
                return
            key(direction)
            time.sleep(0.08)
    raise AssertionError("Cannot reach focus: " + what)


def choose_text(text):
    move_to(text, lambda nodes: by_text(nodes, text))
    key("DPAD_CENTER")


def choose_id(name):
    move_to(name, lambda nodes: resource(nodes, name))
    key("DPAD_CENTER")


def menu(text):
    key("SOFT_LEFT")
    wait_until("Options menu: " + text, lambda ui: by_text(ui, text))
    choose_text(text)


def scoped_screenshot(name, marker):
    nodes = wait_until(name, lambda ui: resource(ui, marker))
    for target in resource(nodes, marker):
        l, t, r, b = rect(target)
        assert 0 <= l < r <= 240 and 0 <= t < b <= 320, (name, target)
    screenshot(name)


def check_timer_presets():
    key("4")
    wait_until("Timer page", lambda ui: resource(ui, "timers_list") or resource(ui, "timers_placeholder"))
    before = len(resource(snapshot(), "timer_time"))
    menu("Timer presets")
    wait_until("Preset list opened", lambda ui: by_text(ui, "1 min") and by_text(ui, "5 min"))
    # On the actual 240x320 screen the last radio option is below the viewport.
    # Traverse the scrollable list physically, prove 60 is reachable, and verify
    # that it creates the ordinary editable one-hour draft, not an automatic run.
    move_to("60 minute preset", lambda ui: by_text(ui, "60 min"))
    screenshot("timer-preset-60-focused")
    key("DPAD_CENTER")
    hour_draft = wait_until("Normal editable one-hour preset", lambda ui: resource(ui, "edit_timer_initial_time"))
    hour_text = resource(hour_draft, "edit_timer_initial_time")[0]["text"]
    assert hour_text == "01:00:00", hour_text
    screenshot("timer-preset-60-edit")
    key("BACK")
    wait_until("Canceled one-hour preset", lambda ui: not resource(ui, "edit_timer_initial_time") and resource(ui, "timers_list"))
    assert len(resource(snapshot(), "timer_time")) == before, "Canceled 60-minute preset created a timer"

    menu("Timer presets")
    wait_until("Preset list reopened", lambda ui: by_text(ui, "1 min") or by_text(ui, "60 min"))
    choose_text("1 min")
    draft = wait_until("Normal editable one-minute preset", lambda ui: resource(ui, "edit_timer_initial_time"))
    preset = resource(draft, "edit_timer_initial_time")[0]["text"]
    assert preset == "01:00", preset
    screenshot("timer-preset-edit")
    choose_id("edit_timer_initial_time")
    wait_until("Editable preset duration picker", lambda ui: resource(ui, "my_time_picker_seconds"))
    screenshot("timer-preset-duration-picker")
    key("BACK")
    wait_until("Returned to unchanged timer draft", lambda ui: any(
        node.get("text") == "01:00" for node in resource(ui, "edit_timer_initial_time")
    ))
    key("BACK")
    wait_until("Canceled preset", lambda ui: not resource(ui, "edit_timer_initial_time") and resource(ui, "timers_list"))
    assert len(resource(snapshot(), "timer_time")) == before, "Canceled one-minute preset created a timer"
    # Make a separate actual timer through the ordinary platform entry point, on this isolated device.
    start_silent_platform_command("-a", "android.intent.action.SET_TIMER", "-p", PACKAGE,
          "--ei", "android.intent.extra.alarm.LENGTH", "8",
          "--es", "android.intent.extra.alarm.MESSAGE", "ShomerQATimer",
          "--ez", "android.intent.extra.alarm.SKIP_UI", "true")
    wait_until("Synthetic timer created", lambda ui: by_text(ui, "ShomerQATimer") or resource(ui, "timer_finished_time") or resource(ui, "timer_time"))
    # The documented SET_TIMER skip-UI path must start an 8-second timer; observe actual expiry.
    # Exact system alert UI may differ based on permission; retain notification evidence as fallback.
    deadline = time.monotonic() + 30
    completed = False
    full_screen = False
    while time.monotonic() < deadline:
        try:
            ui = snapshot()
        except (ET.ParseError, subprocess.SubprocessError):
            time.sleep(0.5)
            continue
        full_screen = bool(resource(ui, "timer_finished_time") and by_text(ui, "ShomerQATimer"))
        # Notification carries the unique synthetic label as contentTitle and
        # the same finished-timer tag; query only the isolated QA emulator.
        notifications = shell("dumpsys", "notification", "--noredact")
        if full_screen or (
            "clock.finished.timer" in notifications and PACKAGE in notifications
            and "ShomerQATimer" in notifications
        ):
            completed = True
            screenshot("timer-finished")
            break
        time.sleep(1)
    assert completed, "Synthetic timer did not produce uniquely labeled completion evidence"
    if full_screen:
        key("DPAD_RIGHT")
        wait_until("Finished timer dismissed", lambda ui: not resource(ui, "timer_finished_time"))
    else:
        key("BACK")


def choose_shomer_theme(name):
    key("1")
    menu("Settings")
    choose_id("settings_color_customization_holder")
    wait_until("Color customization", lambda ui: resource(ui, "customization_theme_holder"))
    choose_id("customization_theme_holder")
    wait_until("Available Shomer looks", lambda ui: by_text(ui, "Shomer Light") and by_text(ui, "Shomer Dark"))
    choose_text(name)
    choose_id("dpad_save_row_holder")
    wait_until("Returned from saved theme", lambda ui: resource(ui, "settings_softkeys") or resource(ui, "clock_time"))
    if resource(snapshot(), "settings_softkeys"):
        key("BACK")
    wait_until("Clock after theme selection", lambda ui: resource(ui, "clock_time"))


def assert_all_tab_palettes(mode, rgb):
    for digit, tab, marker in (("2", "alarm", "alarm_fragment"), ("4", "timer", "timer_fragment"),
                               ("3", "stopwatch", "stopwatch_time")):
        key(digit)
        scoped_screenshot(tab + "-" + mode, marker)
        assert_screenshot_palette(tab + "-" + mode, rgb)
    key("1")
    wait_until("Returned to Clock after theme page checks", lambda ui: resource(ui, "clock_time"))



def check_explicit_themes():
    choose_shomer_theme("Shomer Dark")
    scoped_screenshot("clock-explicit-dark", "clock_time")
    assert_screenshot_palette("clock-explicit-dark", (0x0b, 0x0e, 0x13))
    assert_all_tab_palettes("explicit-dark", (0x0b, 0x0e, 0x13))
    choose_shomer_theme("Shomer Light")
    scoped_screenshot("clock-explicit-light", "clock_time")
    assert_screenshot_palette("clock-explicit-light", (0xe2, 0xec, 0xf7))
    assert_all_tab_palettes("explicit-light", (0xe2, 0xec, 0xf7))
    choose_shomer_theme("Follow system")



def check_settings_tab_preference():
    key("1")
    menu("Settings")
    scoped_screenshot("settings-light-or-system", "settings_softkeys")
    choose_id("settings_default_tab_holder")
    wait_until("Start tab choices", lambda ui: by_text(ui, "Timer"))
    choose_text("Timer")
    wait_until("Timer preference saved", lambda ui: any(n.get("text") == "Timer" for n in resource(ui, "settings_default_tab")))
    key("BACK")
    shell("am", "force-stop", PACKAGE)
    launcher()
    wait_until("Saved Timer startup", lambda ui: resource(ui, "timers_list") or resource(ui, "timers_placeholder"))
    menu("Settings")
    choose_id("settings_default_tab_holder")
    choose_text("Clock")
    key("BACK")
    shell("am", "force-stop", PACKAGE)
    launcher()
    wait_until("Restored Clock startup", lambda ui: resource(ui, "clock_time"))


def check_alarm():
    # Future synthetic alarm, deliberately far enough not to ring while testing.
    now = datetime.datetime.fromtimestamp(int(shell("date", "+%s")), tz=datetime.timezone.utc)
    offset = shell("date", "+%z")
    if re.fullmatch(r"[+-]\d{4}", offset):
        shift = (int(offset[1:3]) * 60 + int(offset[3:])) * (-1 if offset[0] == "-" else 1)
        now += datetime.timedelta(minutes=shift)
    target = (now + datetime.timedelta(minutes=20))
    start_silent_platform_command("-a", "android.intent.action.SET_ALARM", "-p", PACKAGE,
          "--ei", "android.intent.extra.alarm.HOUR", str(target.hour),
          "--ei", "android.intent.extra.alarm.MINUTES", str(target.minute),
          "--es", "android.intent.extra.alarm.MESSAGE", "ShomerQAAlarm",
          "--ez", "android.intent.extra.alarm.SKIP_UI", "true")
    # SET_ALARM is asynchronous and its helper finishes silently; launching a
    # second Splash intent while the helper is finishing races the activity
    # stack. Require the actual new summary at the expected scheduled local
    # time on the resumed Clock before separately launching SHOW_ALARMS.
    expected_12h = f"{target.hour % 12 or 12}:{target.minute:02d} {'AM' if target.hour < 12 else 'PM'}".lower()
    expected_24h = f"{target.hour:02d}:{target.minute:02d}"
    def scheduled_summary(ui):
        return bool(resource(ui, "clock_time")) and any(
            expected_12h in row.get("text", "").lower() or expected_24h in row.get("text", "")
            for row in resource(ui, "clock_alarm")
        )
    wait_until("Silent alarm command finished and expected alarm is scheduled", scheduled_summary)
    screenshot("clock-alarm-scheduled-summary")
    start("-a", "android.intent.action.SHOW_ALARMS", "-p", PACKAGE)
    wait_until("Explicit SHOW_ALARMS opened Alarm tab after scheduler settled",
               lambda ui: resource(ui, "alarms_list"))
    # The newly added row can be below the 240x320 viewport; traverse real
    # physical focus until the unique synthetic label is visible and focused.
    move_to("Synthetic alarm row", lambda ui: by_text(ui, "ShomerQAAlarm"))
    wait_until("Synthetic alarm visible after D-pad scroll", lambda ui: by_text(ui, "ShomerQAAlarm"))
    key("DPAD_RIGHT")
    time.sleep(0.6)
    alarm_dump = shell("dumpsys", "alarm")
    assert PACKAGE in alarm_dump and "AlarmReceiver" in alarm_dump, "No Clock alarm receiver registration in AlarmManager state"
    screenshot("alarm-scheduled")
    assert_screenshot_palette("alarm-scheduled", (0xe2, 0xec, 0xf7))
    key("DPAD_LEFT")
    # Verify Clock summary survives returning to the clock, without altering any real device.
    key("1")
    wait_until("Clock summary", lambda ui: resource(ui, "clock_alarm"))



def main():
    assert_installed()
    launcher()
    wait_until("Clock landing and tabs", lambda ui: resource(ui, "clock_time") and resource(ui, "tab_stopwatch") and resource(ui, "soft_next"))
    scoped_screenshot("clock-follow-system", "clock_time")
    wait_until("Clock primary Add time zone action visible", lambda ui: by_text(ui, "Add time zone"))
    shell("cmd", "uimode", "night", "yes")
    time.sleep(1)
    scoped_screenshot("clock-follow-system-dark", "clock_time")
    assert_screenshot_palette("clock-follow-system-dark", (0x0b, 0x0e, 0x13))
    assert_all_tab_palettes("system-dark", (0x0b, 0x0e, 0x13))
    shell("cmd", "uimode", "night", "no")
    time.sleep(1)
    scoped_screenshot("clock-follow-system-light", "clock_time")
    assert_screenshot_palette("clock-follow-system-light", (0xe2, 0xec, 0xf7))
    key("SOFT_RIGHT")
    wait_until("Alarm tab", lambda ui: resource(ui, "alarms_list") or resource(ui, "alarms_placeholder") or resource(ui, "alarms_add"))
    screenshot("alarm-system-light")
    assert_screenshot_palette("alarm-system-light", (0xe2, 0xec, 0xf7))
    key("4")
    wait_until("Timer tab", lambda ui: resource(ui, "timers_list") or resource(ui, "timers_placeholder") or resource(ui, "timers_add"))
    screenshot("timer-system-light")
    assert_screenshot_palette("timer-system-light", (0xe2, 0xec, 0xf7))
    key("1")
    wait_until("Clock tab", lambda ui: resource(ui, "clock_time"))
    key("3")
    wait_until("Stopwatch tab", lambda ui: resource(ui, "stopwatch_time"))
    screenshot("stopwatch-system-light")
    assert_screenshot_palette("stopwatch-system-light", (0xe2, 0xec, 0xf7))
    start("-a", "org.fossify.clock.TOGGLE_STOPWATCH", "-p", PACKAGE)
    initial = elapsed(wait_until("stopped stopwatch", elapsed))
    screenshot("stopwatch-shortcut-system-light")
    assert_screenshot_palette("stopwatch-shortcut-system-light", (0xe2, 0xec, 0xf7))
    key("DPAD_CENTER")
    time.sleep(2)
    key("DPAD_RIGHT")
    time.sleep(0.25)
    screenshot("stopwatch-after-record-lap")
    key("DPAD_CENTER")
    screenshot("stopwatch-after-pause")
    assert_screenshot_palette("stopwatch-after-pause", (0xe2, 0xec, 0xf7))
    paused = wait_until("paused elapsed time and saved lap", lambda ui: (
        bool(elapsed(ui)) and elapsed(ui) != initial and resource(ui, "lap_order")
    ))
    lap_rows = resource(paused, "lap_order")
    assert len(lap_rows) >= 2, "Completed and live lap rows must both fit on the compact screen"
    elapsed_at_pause = elapsed(paused)
    time.sleep(1)
    assert elapsed(snapshot()) == elapsed_at_pause, "Stopwatch did not remain paused"
    menu("Lap summary")
    summary = wait_until("Completed lap statistics", lambda ui: any(
        "Completed laps: 1" in n.get("text", "") and "Best:" in n.get("text", "") and "Average:" in n.get("text", "")
        for n in ui))
    screenshot("stopwatch-lap-summary")
    assert_screenshot_palette("stopwatch-lap-summary", (0xf1, 0xf7, 0xfd))
    key("BACK")
    key("DPAD_LEFT")
    wait_until("reset time and cleared laps", lambda ui: elapsed(ui) == initial and not resource(ui, "lap_order"))
    check_settings_tab_preference()
    check_explicit_themes()
    check_alarm()
    check_timer_presets()
    print("PASS: Clock landing, tab/softkey navigation, system theme changes, stopwatch completed lap summary, persisted startup preference, synthetic alarm and timer presets")


def timer_only():
    """Independent first-run timer fixture; full journey starts with fresh app state."""
    global SCREENS
    previous = SCREENS
    SCREENS = previous / "timer-only"
    try:
        assert_installed()
        launcher()
        wait_until("Independent timer fixture fresh Clock landing", lambda ui: resource(ui, "clock_time"))
        check_timer_presets()
        print("PASS: independent fresh timer-only fixture")
    finally:
        SCREENS = previous


def reset_isolated_fixture():
    assert os.environ.get("ANDROID_SERIAL") == "emulator-5554"
    assert shell("getprop", "ro.kernel.qemu") == "1", "Refuse to reset non-emulator data"
    assert "shomer-e2e" in adb("emu", "avd", "name"), "Refuse to reset a non-CI AVD"
    exact_apk = Path(".ci-inputs/clock-release-test-signed.apk")
    assert exact_apk.is_file(), "Missing already-verified release test APK"
    shell("am", "force-stop", PACKAGE)
    assert "Success" in shell("pm", "clear", PACKAGE), "Could not reset isolated CI app state"
    install_result = subprocess.check_output(("adb", "install", "-r", "-g", str(exact_apk)), text=True, timeout=90)
    assert "Success" in install_result, install_result
    print("Fresh isolated app state restored using the exact same tested release APK (no rebuild)")


def both_journeys():
    failures = []
    try:
        timer_only()
    except Exception as error:
        traceback.print_exc()
        failures.append(f"independent timer fixture: {error}")
    reset_isolated_fixture()
    try:
        main()
    except Exception as error:
        traceback.print_exc()
        failures.append(f"full journey: {error}")
    if failures:
        raise SystemExit("Native Clock failures: " + " | ".join(failures))
    print("PASS: both isolated native Clock journeys")


if __name__ == "__main__":
    both_journeys()
