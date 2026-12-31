"""Black-box Android 11 smoke on the ephemeral CI device, not a handset."""
import os
import re
import subprocess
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


def main():
    assert_installed()
    launcher()
    wait_until("Clock landing and tabs", lambda ui: resource(ui, "clock_time") and resource(ui, "tab_stopwatch") and resource(ui, "soft_next"))
    key("SOFT_RIGHT")
    wait_until("Alarm tab", lambda ui: resource(ui, "alarms_list") or resource(ui, "alarms_placeholder") or resource(ui, "alarms_add"))
    key("4")
    wait_until("Timer tab", lambda ui: resource(ui, "timers_list") or resource(ui, "timers_placeholder") or resource(ui, "timers_add"))
    key("1")
    wait_until("Clock tab", lambda ui: resource(ui, "clock_time"))
    key("3")
    wait_until("Stopwatch tab", lambda ui: resource(ui, "stopwatch_time"))
    start("-a", "org.fossify.clock.TOGGLE_STOPWATCH", "-p", PACKAGE)
    initial = elapsed(wait_until("stopped stopwatch", elapsed))
    key("DPAD_CENTER")
    time.sleep(2)
    key("DPAD_RIGHT")
    time.sleep(0.25)
    key("DPAD_CENTER")
    paused = wait_until("paused elapsed time and saved lap", lambda ui: (
        bool(elapsed(ui)) and elapsed(ui) != initial and resource(ui, "lap_order")
    ))
    elapsed_at_pause = elapsed(paused)
    time.sleep(1)
    assert elapsed(snapshot()) == elapsed_at_pause, "Stopwatch did not remain paused"
    key("DPAD_LEFT")
    wait_until("reset time and cleared laps", lambda ui: elapsed(ui) == initial and not resource(ui, "lap_order"))
    print("PASS: installed Clock, opened Stopwatch, started, recorded a lap, paused, and reset with D-pad")


if __name__ == "__main__":
    main()
