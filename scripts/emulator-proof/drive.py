import re
import subprocess
import sys
import time
import traceback
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "com.hiromishikata.meetingvoiceinput"
SERVICE = f"{PKG}/{PKG}.adapter.accessibility.DictationAccessibilityService"
SCENARIO, APKS, OUT = sys.argv[1], Path(sys.argv[2]).resolve(), Path(sys.argv[3]).resolve()
HERE = Path(__file__).resolve().parent
OUT.mkdir(parents=True, exist_ok=True)
SERVER_LOG = OUT / "fake-server.log"
presses = []
shots = 0
problems = []
system_dark = False
pause = 3


def note(line):
    print(line, flush=True)
    with (OUT / "log.txt").open("a") as log:
        log.write(line + "\n")


def adb(*parts, check=False):
    done = subprocess.run(["adb", *parts], capture_output=True, text=True, errors="replace", check=check, timeout=120)
    return done.stdout.replace("\r", "")


def shell(command):
    return adb("shell", command)


def dump():
    for _ in range(3):
        shell("rm -f /sdcard/window.xml; uiautomator dump /sdcard/window.xml")
        xml = adb("exec-out", "cat", "/sdcard/window.xml")
        try:
            return [node.attrib for node in ET.fromstring(xml).iter("node")]
        except ET.ParseError:
            time.sleep(1)
    return []


def texts(nodes):
    return [value for node in nodes for value in (node.get("text"), node.get("content-desc")) if value]


def has(nodes, needle):
    return any(needle.casefold() in value.casefold() for value in texts(nodes))


def find(nodes, needle, exact=True):
    for node in nodes:
        for value in (node.get("text", ""), node.get("content-desc", "")):
            hit = value.casefold() == needle.casefold() if exact else needle.casefold() in value.casefold()
            if hit:
                return node
    return None


def center(node):
    x1, y1, x2, y2 = (int(v) for v in re.findall(r"\d+", node["bounds"]))
    return (x1 + x2) // 2, (y1 + y2) // 2


def screencap(name):
    with (OUT / f"{name}.png").open("wb") as image:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=image, check=True, timeout=60)


def is_app(nodes):
    return bool(nodes) and nodes[0].get("package") == PKG


def shot(label, nodes=None, dark=True):
    global shots
    shots += 1
    name = f"{shots:02d}-{re.sub(r'[^a-z0-9]+', '-', label.lower()).strip('-')[:40]}"
    screencap(name)
    nodes = dump() if nodes is None else nodes
    buttons = [n.get("text") for n in nodes if n.get("class") == "android.widget.Button" and n.get("package") == PKG]
    note(f"SHOT {name} | buttons={buttons if is_app(nodes) else 'n/a'} | {' | '.join(texts(nodes))[:700]}")
    if is_app(nodes):
        if len(buttons) > 1 and not has(nodes, "Meeting Voice Input Settings"):
            problems.append(f"{name}: {len(buttons)} buttons on one app screen")
        if dark and SCENARIO not in {"b", "d"} and not system_dark:
            shell("cmd uimode night yes")
            time.sleep(3)
            screencap(f"{name}-dark")
            shell("cmd uimode night no")
            time.sleep(3)


def record(what, screen):
    presses.append(f"{len(presses) + 1}. {what} (on: {screen})")
    note(f"PRESS {presses[-1]}")


def tap(node, screen, what=None):
    record(what or f"tap '{node.get('text') or node.get('content-desc')}'", screen)
    x, y = center(node)
    shell(f"input tap {x} {y}")
    time.sleep(pause)


def back(screen):
    record("press Back", screen)
    shell("input keyevent KEYCODE_BACK")
    time.sleep(pause)


def screen_title(nodes):
    values = texts(nodes)
    return " | ".join(values[:2])[:60] if values else "blank"


def wait_until(predicate, seconds, step=3):
    end = time.time() + seconds
    while time.time() < end:
        result = predicate()
        if result:
            return result
        time.sleep(step)
    return None


def version_code():
    found = re.search(r"versionCode=(\d+)", shell(f"dumpsys package {PKG}"))
    return int(found.group(1)) if found else 0


def set_clock(clock):
    day = shell("date -u -d @$(($(date +%s)+86400)) +%Y-%m-%d").strip()
    target = int(subprocess.check_output(["date", "-u", "-d", f"{day} {clock}", "+%s"], text=True))
    shell("settings put global auto_time 0")
    time.sleep(pause + 2)
    for attempt in range(5):
        shell(f"cmd alarm set-time {target * 1000}")
        time.sleep(pause * 3 + 1)
        now = int(shell("date +%s").strip())
        if 0 <= now - target < 40:
            note(f"CLOCK set to {shell('date -u').strip()}")
            return
        note(f"CLOCK reverted to {shell('date -u').strip()}, setting it again")
    raise SystemExit("the emulator clock did not stay where it was set")


def start_server():
    log = SERVER_LOG.open("w")
    subprocess.Popen([sys.executable, "-I", str(HERE / "fake-release-server.py"), "--apk", str(APKS / "app-new.apk")], stdout=log, stderr=log)
    time.sleep(1)


def install(name):
    out = adb("install", str(APKS / name))
    note(f"install {name}: {out.strip()}")
    if "Success" not in out:
        raise SystemExit(f"install failed: {name}")


def launch():
    shell(f"am start -W -n {PKG}/.MainActivity")
    time.sleep(3)


def overlay_point():
    blocks = re.split(r"\n  Window #", shell("dumpsys window windows"))
    for block in blocks:
        if PKG in block and "ACCESSIBILITY_OVERLAY" in block:
            frame = re.search(r"(?<![a-zA-Z])frame=\[(\d+),(\d+)\]\[(\d+),(\d+)\]", block) or re.search(r"mFrame=\[(\d+),(\d+)\]\[(\d+),(\d+)\]", block)
            if frame:
                x1, y1, x2, y2 = (int(v) for v in frame.groups())
                note(f"overlay frame {frame.group(0)}")
                return (x1 + x2) // 2, (y1 + y2) // 2
    note("overlay window not found")
    return None


def dictate():
    time.sleep(5)
    nodes = dump()
    shot("try-screen", nodes)
    if "mInputShown=true" in shell("dumpsys input_method"):
        problems.append("the soft keyboard is open on the try screen")
    time.sleep(8)
    point = wait_until(overlay_point, 20)
    if not point:
        problems.append("floating microphone button was not on screen")
        return
    screencap("mic-visible")
    record("tap the floating microphone", screen_title(nodes))
    shell(f"input tap {point[0]} {point[1]}")
    time.sleep(1)
    screencap("recording-1s")
    time.sleep(7)
    screencap("recording-8s")
    record("tap the red button to stop", "screen after the text arrived")
    shell(f"input tap {point[0]} {point[1]}")
    time.sleep(3)
    screencap("stopped")
    nodes = dump()
    shot("after-dictation", nodes)
    if not has(nodes, "Voice input works"):
        problems.append("dictated text did not reach the try screen")
    if not has(nodes, "hello from the emulator proof"):
        problems.append("the dictated text is not visible on the screen")


def follow(limit=40, stop_at_try=True):
    flags = {"denied": False, "restricted_allowed": False}
    unknown = 0
    for _ in range(limit):
        nodes = dump()
        title = screen_title(nodes)
        denied = has(nodes, "denied access") or has(nodes, "Restricted setting")
        if is_app(nodes):
            if has(nodes, "Voice input works"):
                return flags
            if has(nodes, "Try voice input") and stop_at_try:
                dictate()
                return flags
            buttons = [n for n in nodes if n.get("class") == "android.widget.Button"]
            if not buttons:
                pressable = [n for n in nodes if n.get("clickable") == "true" and n.get("package") == PKG]
                buttons = pressable if len(pressable) == 1 else []
            if buttons:
                shot(title, nodes)
                tap(buttons[0], title, f"tap '{buttons[0].get('text') or buttons[0].get('content-desc') or title}'")
                continue
        elif find(nodes, "While using the app") or (find(nodes, "Allow") and nodes[0].get("package", "").endswith("permissioncontroller")):
            shot("permission-dialog", nodes)
            tap(find(nodes, "While using the app") or find(nodes, "Allow"), "OS permission dialog")
            continue
        elif denied and (find(nodes, "Close") or find(nodes, "OK")):
            flags["denied"] = True
            shot("restricted-setting-denied", nodes)
            tap(find(nodes, "Close") or find(nodes, "OK"), "OS restricted setting dialog")
            back("accessibility settings")
            continue
        elif has(nodes, "Play Protect") or find(nodes, "Install without scanning"):
            shot("play-protect", nodes)
            node = find(nodes, "Install without scanning") or find(nodes, "More details", False) or find(nodes, "Got it")
            tap(node, "OS Play Protect dialog")
            continue
        elif find(nodes, "Update") and has(nodes, "update this app"):
            shot("install-confirmation", nodes)
            tap(find(nodes, "Update"), "OS install confirmation")
            return flags
        elif has(nodes, "Allow from this source"):
            switches = [n for n in nodes if n.get("checkable") == "true"]
            shot("unknown-sources", nodes)
            if switches and switches[0].get("checked") != "true":
                tap(find(nodes, "Allow from this source", False), "OS unknown sources page")
                if wait_until(lambda: is_app(dump()), 15, 2):
                    note("the app came to the front after allowing installs from this source")
                    shot("app-came-forward-after-unknown-sources-allow", dark=False)
                else:
                    problems.append("UNGUIDED: the app did not come to the front after allowing installs from this source")
            else:
                back("OS unknown sources page")
            continue
        elif find(nodes, "Allow restricted settings"):
            shot("app-info-menu", nodes)
            tap(find(nodes, "Allow restricted settings"), "OS app info menu")
            flags["restricted_allowed"] = True
            time.sleep(2)
            continue
        elif has(nodes, "full control"):
            shot("accessibility-allow-dialog", nodes)
            tap(find(nodes, "Allow"), "OS full control dialog")
            if wait_until(lambda: is_app(dump()), 15, 2):
                note("the app came to the front after allowing full control")
                shot("app-came-forward-after-full-control-allow", dark=False)
            else:
                problems.append("UNGUIDED: the app did not come to the front after allowing full control")
            continue
        elif has(nodes, "Use Meeting Voice Input"):
            switches = [n for n in nodes if n.get("checkable") == "true"]
            shot("service-page", nodes)
            if switches and switches[0].get("checked") != "true":
                tap(find(nodes, "Use Meeting Voice Input", False), "OS service page")
            elif not is_app(dump()):
                back("OS service page")
            continue
        elif has(nodes, "Force stop") or has(nodes, "App info"):
            shot("app-info", nodes)
            more = find(nodes, "More options")
            if more and not flags["restricted_allowed"]:
                tap(more, "OS app info page", "tap the menu at the top right")
            else:
                back("OS app info page")
            continue
        elif has(nodes, "Downloaded apps") or has(nodes, "Screen reader"):
            enabled = SERVICE.split("/")[0] in shell("settings get secure enabled_accessibility_services")
            shot("accessibility-list", nodes)
            if enabled:
                if not is_app(dump()):
                    back("OS accessibility list")
            else:
                tap(find(nodes, "Meeting Voice Input", False), "OS accessibility list")
            continue
        unknown += 1
        shot(f"unrecognised-{unknown}", nodes)
        if unknown >= 3:
            problems.append(f"no recognised next action: {' | '.join(texts(nodes))[:300]}")
            return flags
        time.sleep(4)
    problems.append("step limit reached")
    return flags


def notification_posted():
    return "Updates are available" in shell("dumpsys notification --noredact")


def run_update():
    install("app-old.apk")
    for permission in ("RECORD_AUDIO", "POST_NOTIFICATIONS"):
        shell(f"pm grant {PKG} android.permission.{permission}")
    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    def service_bound():
        shell(f"settings put secure enabled_accessibility_services {SERVICE}")
        shell("settings put secure accessibility_enabled 1")
        time.sleep(8)
        enabled = PKG in shell("settings get secure enabled_accessibility_services")
        return enabled and overlay_point()

    if not wait_until(service_bound, 60):
        raise SystemExit("the old build's accessibility service did not stay enabled")
    start_server()
    set_clock("10:58:40")
    update_by_notification()
    shell("input keyevent KEYCODE_HOME")
    old_pid = shell(f"pidof {PKG}").strip()
    adb("root")
    adb("wait-for-device")
    shell(f"kill $(pidof {PKG})")

    def new_pid():
        pid = shell(f"pidof {PKG}").strip()
        return pid if pid and pid != old_pid else None

    restarted_pid = wait_until(new_pid, 30, 2)
    time.sleep(8)
    note(f"service reconnect pids: old={old_pid or 'none'} new={restarted_pid or 'none'}")
    nodes = dump()
    shot("after-service-reconnect", nodes, dark=False)
    if is_app(nodes):
        problems.append("the app came to the front after the service reconnect")
    if not restarted_pid:
        problems.append("the app process did not come back after the service reconnect")


def update_by_notification():
    launch()
    shot("old-build-in-use", dark=False)
    shell("input keyevent KEYCODE_HOME")
    if notification_posted():
        problems.append("notification existed before the check time")
    if not wait_until(notification_posted, 150):
        problems.append("update notification was not posted")
        return len(presses)
    note(f"notification posted at device time {shell('date -u').strip()}; server log: {SERVER_LOG.read_text().strip()}")
    shell("cmd statusbar expand-notifications")
    time.sleep(2)
    nodes = dump()
    shot("update-notification", nodes)
    preparation = len(presses)
    tap(find(nodes, "Updates are available", False), "notification shade")
    follow(stop_at_try=False)
    if not wait_until(lambda: version_code() == 24, 90):
        problems.append("the update was not installed")
        return preparation
    note("installed versionCode 24")
    time.sleep(20)
    screencap("after-install-banner")
    opened_itself = is_app(dump())
    if not opened_itself:
        shell("input tap 540 220")
        time.sleep(3)
    nodes = dump()
    if opened_itself:
        note("the app came to the front by itself after the install")
        problems.append("the app came to the front by itself after the install; the service only reconnected")
    elif is_app(nodes):
        record("tap the 'Update installed' banner", "home screen")
    else:
        shot("after-install", nodes)
        shell("cmd statusbar expand-notifications")
        time.sleep(2)
        nodes = dump()
        shot("after-install-notifications", nodes)
        item = find(nodes, "Update installed")
        if item:
            tap(item, "notification shade")
        else:
            problems.append("UNGUIDED: after the install no screen and no notification says what to do next")
            shell("cmd statusbar collapse")
            record("open the app from its launcher icon (nothing on screen said to)", "home screen")
            launch()
    follow()
    return preparation


def install_through_downloads(name="app-new.apk", open_app=True):
    for _ in range(12):
        if "pushed" in adb("push", str(APKS / name), "/sdcard/Download/meeting-voice-input.apk") or shell("ls /sdcard/Download/meeting-voice-input.apk").strip().endswith(".apk"):
            break
        time.sleep(5)
    shell("am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Download/meeting-voice-input.apk")
    shell("am start -W -a android.intent.action.VIEW_DOWNLOADS")
    time.sleep(3)

    def step():
        nodes = dump()
        if find(nodes, "Open") and has(nodes, "installed"):
            return nodes
        target = find(nodes, "Install") or find(nodes, "Install without scanning") or find(nodes, "More details", False)
        if not target and has(nodes, "Allow from this source"):
            switches = [n for n in nodes if n.get("checkable") == "true"]
            if switches and switches[0].get("checked") != "true":
                target = find(nodes, "Allow from this source", False)
            else:
                shell("input keyevent KEYCODE_BACK")
        if not target:
            target = find(nodes, "Settings") or find(nodes, "meeting-voice-input.apk", False)
        if target:
            x, y = center(target)
            shell(f"input tap {x} {y}")
        time.sleep(pause)
        return None

    nodes = wait_until(step, 120, 1)
    if not nodes:
        raise SystemExit("installation through Downloads did not finish")
    if not open_app:
        shell("input keyevent KEYCODE_HOME")
        return
    x, y = center(find(nodes, "Open"))
    shell(f"input tap {x} {y}")
    time.sleep(5)


def run_restricted():
    start_server()
    install_through_downloads()
    flags = follow()
    if not flags["denied"]:
        problems.append("the Restricted Setting block did not appear")


def run_phone_state():
    global system_dark, pause
    pause = 1.5
    start_server()
    install_through_downloads("app-old.apk", open_app=False)
    for permission in ("RECORD_AUDIO", "POST_NOTIFICATIONS"):
        shell(f"pm grant {PKG} android.permission.{permission}")
    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    set_clock("10:58:50")

    def in_front():
        if is_app(dump()):
            return True
        note("am start: " + " | ".join(shell(f"am start -W -n {PKG}/.MainActivity").split("\n")))
        time.sleep(3)
        return None

    if not wait_until(in_front, 40):
        raise SystemExit("preparation: v23 did not come to the front")
    button = None
    for _ in range(4):
        nodes = dump()
        button = find(nodes, "Open accessibility settings")
        if button:
            break
        shell("input swipe 500 1800 500 700 300")
        time.sleep(2)
    if not button:
        raise SystemExit("preparation: v23 shows no way to the accessibility settings")
    shot("v23-screen", nodes, dark=False)
    tap(button, "v23 settings screen")
    item = wait_until(lambda: find(dump(), "Meeting Voice Input", False), 20)
    if not item:
        raise SystemExit("preparation: the service is not in the accessibility list")
    tap(item, "OS accessibility list")
    nodes = dump()
    shot("v23-access-denied", nodes)
    if not has(nodes, "denied access"):
        raise SystemExit("preparation: the Restricted Setting block did not appear on v23")
    tap(find(nodes, "Close") or find(nodes, "OK"), "OS restricted setting dialog")
    back("accessibility settings")
    if not is_app(dump()):
        raise SystemExit("preparation: Back did not return to v23")
    if SERVICE.split("/")[0] in shell("settings get secure enabled_accessibility_services"):
        raise SystemExit("preparation: the accessibility service is enabled")
    shell("cmd uimode night yes")
    system_dark = True
    time.sleep(3)
    shot("v23-after-denial-dark-theme")
    preparation = update_by_notification()
    for index, press in enumerate(presses):
        note(f"{'PREPARATION' if index < preparation else 'FROM NOTIFICATION'} {press}")
    note(f"PREPARATION PRESS COUNT {preparation}")
    note(f"PRESS COUNT FROM UPDATE NOTIFICATION {len(presses) - preparation}")


def capture_screens_screen(step, places):
    for scale in ("1.0", "1.5"):
        shell(f"settings put system font_scale {scale}")
        time.sleep(3)
        for dark in (False, True):
            shell(f"cmd uimode night {'yes' if dark else 'no'}")
            time.sleep(3)
            nodes = dump()
            name = f"e-{step}-font{scale}-{'dark' if dark else 'light'}"
            screencap(name)
            buttons = [node for node in nodes if node.get("class") == "android.widget.Button" and node.get("package") == PKG]
            place_found = any(has(nodes, place) for place in places)
            if not is_app(nodes) or not has(nodes, "On the next screen, tap") or not place_found or len(buttons) != 1:
                problems.append(f"{name}: package screen check failed")
            note(f"SCREEN {name} | buttons={[node.get('text') for node in buttons]} | {' | '.join(texts(nodes))[:700]}")
    shell("settings put system font_scale 1.0")
    shell("cmd uimode night no")
    time.sleep(3)


def run_screens():
    install("app-new.apk")
    launch()
    permission_button = wait_until(
        lambda: find([node for node in dump() if node.get("class") == "android.widget.Button"], "Allow microphone", False),
        20,
        1,
    )
    if not permission_button:
        problems.append("scenario e could not reach the permissions screen")
        return
    tap(permission_button, "permissions setup")
    for attempt in range(2):
        if attempt:
            permission_button = wait_until(
                lambda: find([node for node in dump() if node.get("class") == "android.widget.Button"], "Allow microphone", False),
                20,
                1,
            )
            if not permission_button:
                problems.append("scenario e could not show the microphone permission button again")
                return
            tap(permission_button, "permissions setup")
        deny_button = wait_until(
            lambda: find(
                [node for node in dump() if node.get("text", "").startswith("Don")],
                "allow",
                exact=False,
            ),
            20,
            1,
        )
        if not deny_button:
            problems.append("scenario e could not reach the microphone permission dialog")
            return
        tap(deny_button, "OS microphone permission dialog")
    if not wait_until(lambda: is_app(dump()) and has(dump(), "Permissions"), 20, 1):
        problems.append("scenario e did not return to the permissions screen after denial")
    capture_screens_screen("permissions", ("Permissions",))

    shell(f"pm grant {PKG} android.permission.RECORD_AUDIO")
    shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    shell(f"am force-stop {PKG}")
    launch()
    if not wait_until(lambda: is_app(dump()) and has(dump(), "Allow from this source"), 20, 1):
        problems.append("scenario e could not reach the unknown-sources screen")
    capture_screens_screen("unknown-sources", ("Allow from this source",))

    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    shell(f"am force-stop {PKG}")
    launch()
    if not wait_until(lambda: is_app(dump()) and has(dump(), "Meeting Voice Input"), 20, 1):
        problems.append("scenario e could not reach the accessibility screen")
    capture_screens_screen("accessibility", ("Meeting Voice Input",))

    button = find(
        [node for node in dump() if node.get("class") == "android.widget.Button"],
        "Open accessibility settings",
        False,
    )
    if not button:
        problems.append("scenario e could not open accessibility settings")
        return
    tap(button, "accessibility setup")
    for _ in range(10):
        if is_app(dump()):
            break
        shell("input keyevent KEYCODE_BACK")
        time.sleep(1)
    if not wait_until(lambda: is_app(dump()) and has(dump(), "Allow restricted settings"), 20, 1):
        problems.append("scenario e could not reach the restricted-settings screen")
    capture_screens_screen("restricted", ("Allow restricted settings", "⋮"))


def run_check(app):
    start_server()
    install("app-old.apk" if app == "old" else "app-new.apk")
    set_clock("10:58:40")
    launch()
    shot(f"fresh-install-{app}-only-opened", dark=False)
    shell("input keyevent KEYCODE_HOME")
    time.sleep(20)
    before = SERVER_LOG.read_text()
    note(f"server log at {shell('date -u').strip()}: {before.strip() or 'no request'}")
    if "releases" in before:
        problems.append("the check ran before 11:00 UTC")
    reached = wait_until(lambda: "releases" in SERVER_LOG.read_text(), 150)
    note(f"server log at {shell('date -u').strip()}: {SERVER_LOG.read_text().strip() or 'no request'}")
    note(f"clock still after 11:00: {shell('date -u +%H:%M').strip()}")
    if not reached:
        problems.append("no update check after 11:00 UTC passed")
    time.sleep(8)
    adb("root")
    adb("wait-for-device")
    note("preferences: " + shell(f"cat /data/data/{PKG}/shared_prefs/*.xml"))
    if app == "old":
        launch()
        nodes = dump()
        shot("after-11-utc", nodes, dark=False)
        for _ in range(3):
            if find(nodes, "Last update check", False):
                break
            shell("input swipe 500 1800 500 500 300")
            time.sleep(2)
            nodes = dump()
        shot("last-update-check-line", nodes, dark=False)
        if has(nodes, "not run yet"):
            problems.append("the screen still says not run yet")


try:
    adb("wait-for-device")
    shell("input keyevent KEYCODE_WAKEUP")
    shell("wm dismiss-keyguard")
    {"a": run_update, "b": run_restricted, "d": run_phone_state, "e": run_screens, "c-old": lambda: run_check("old"), "c-new": lambda: run_check("new")}[SCENARIO]()
except (Exception, SystemExit) as error:
    problems.append(f"driver stopped: {error}")
    note(traceback.format_exc())
    screencap("driver-stopped")
    note("screen at stop: " + " | ".join(texts(dump())))
(OUT / "presses.txt").write_text("\n".join(presses) + "\n")
(OUT / "logcat.txt").write_text(adb("logcat", "-d", "-s", "UpdateCheckWorker", "InstallApkActivity", "InstallResultReceiver", "DictationService", "AndroidRuntime", "WM-WorkerWrapper"))
note(f"PRESS COUNT {len(presses)}")
note("RESULT " + ("FAIL: " + "; ".join(problems) if problems else "PASS"))
sys.exit(1 if problems else 0)
