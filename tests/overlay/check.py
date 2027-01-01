#!/usr/bin/env python3
"""Run only on an emulator created and destroyed by this process."""
import argparse
import os
from pathlib import Path
import signal
import subprocess
import tempfile
import time
import uuid

ROOT = Path(__file__).resolve().parents[2]
BASE = "de.therightstuff.monostrip"
APP = BASE + ".overlay"


def run(*args, timeout=30, **kwargs):
    return subprocess.run(args, timeout=timeout, check=True, text=True,
                          stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, **kwargs).stdout.strip()


def suite(sdk, image, port, home):
    name = "MonoStrip_" + uuid.uuid4().hex
    env = dict(os.environ, ANDROID_AVD_HOME=home)
    adb = [sdk / "platform-tools/adb", "-s", f"emulator-{port}"]
    run(sdk / "cmdline-tools/latest/bin/avdmanager", "create", "avd", "-n", name,
        "-k", image, "-d", "pixel_6", input="no\n", env=env, timeout=90)
    emulator = subprocess.Popen([sdk / "emulator/emulator", "-avd", name, "-port", str(port),
                                 "-no-window", "-no-audio", "-no-snapshot", "-gpu", "swiftshader_indirect"],
                                env=env, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        deadline = time.monotonic() + 240
        while time.monotonic() < deadline and emulator.poll() is None:
            try:
                if run(*adb, "shell", "getprop", "sys.boot_completed", timeout=5) == "1":
                    break
            except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
                pass
            time.sleep(1)
        else:
            raise SystemExit("Emulator boot failed or timed out")
        if run(*adb, "emu", "avd", "name").splitlines()[0] != name:
            raise SystemExit("Port occupied by another emulator")
        transport = next(line.split("transport_id:")[1] for line in run(adb[0], "devices", "-l").splitlines()
                         if line.split()[:2] == [adb[2], "device"])
        adb = [adb[0], "-t", transport]
        if run(*adb, "shell", "getprop", "ro.boot.qemu.avd_name") != name:
            raise SystemExit("Emulator changed")
        # Install both app identities to catch provider conflicts. Only the harness gets listener access.
        for variant in ("debug", "diagnostic", "publisher", "overlay"):
            apk = ROOT / f"app/build/outputs/apk/fdroid/{variant}/app-fdroid-{variant}.apk"
            run(*adb, "install", "--no-incremental", "-t", "-g", apk, timeout=90)
        run(*adb, "shell", "appops", "set", APP, "SYSTEM_ALERT_WINDOW", "allow")
        run(*adb, "shell", "pm", "grant", APP, "android.permission.DUMP")
        result = run(*adb, "shell", "am", "instrument", "-w", f"{APP}/{BASE}.OverlayChecks", timeout=180)
        passed = 0
        for line in result.splitlines():
            if line.startswith("INSTRUMENTATION_STATUS: scenario="):
                outcome = line.split("=", 1)[1]
                print(outcome)
                if outcome.startswith("PASS "):
                    passed += 1
                elif not outcome.startswith("SKIP "):
                    raise SystemExit("Overlay scenario failed")
        if not passed:
            raise SystemExit("No overlay scenarios passed")
        if "INSTRUMENTATION_RESULT: overlay=passed" not in result.splitlines() or \
                "INSTRUMENTATION_CODE: -1" not in result.splitlines():
            raise SystemExit("Overlay instrumentation failed")
    finally:
        if emulator.poll() is None:
            emulator.terminate()
            try:
                emulator.wait(timeout=15)
            except subprocess.TimeoutExpired:
                emulator.kill()
                emulator.wait()


def interrupted(*_):
    raise SystemExit("Interrupted")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("abi", choices=["arm64-v8a", "x86_64"])
    parser.add_argument("--port", type=int, default=5580, choices=range(5554, 5585, 2), metavar="EVEN_PORT")
    args = parser.parse_args()
    if not os.environ.get("ANDROID_HOME"):
        parser.error("Set ANDROID_HOME")
    sdk = Path(os.environ["ANDROID_HOME"])
    image = f"system-images;android-35;default;{args.abi}"
    for path in ["cmdline-tools/latest/bin/avdmanager", "platform-tools/adb", "emulator/emulator",
                 image.replace(";", "/") + "/system.img"]:
        if not (sdk / path).is_file():
            parser.error(f"Missing SDK component {path}")
    subprocess.run(["./gradlew", "assembleFdroidDebug", "assembleFdroidDiagnostic",
                    "assembleOverlay", "assemblePublisher"], cwd=ROOT, check=True)
    signal.signal(signal.SIGTERM, interrupted)
    signal.signal(signal.SIGINT, interrupted)
    with tempfile.TemporaryDirectory(prefix="monostrip-") as home:
        try:
            suite(sdk, image, args.port, home)
        except (subprocess.CalledProcessError, subprocess.TimeoutExpired) as error:
            raise SystemExit(f"Failed or timed out running {Path(error.cmd[0]).name}") from None
