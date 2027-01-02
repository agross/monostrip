"""Check merged APK identities and updater isolation."""
import argparse
from pathlib import Path
import subprocess
from zipfile import ZipFile

package = "de.therightstuff.monostrip"
versions = set()
parser = argparse.ArgumentParser()
parser.add_argument("--diagnostic", action="store_true")
diagnostic = parser.parse_args().diagnostic
identity = package + ".diagnostic" if diagnostic else package
for flavor in (("fdroid",) if diagnostic else ("github", "fdroid")):
    apk = Path(f"app/build/outputs/apk/{flavor}/release/app-{flavor}-release-unsigned.apk")
    if diagnostic:
        apk = Path("app/build/outputs/apk/fdroid/diagnostic/app-fdroid-diagnostic.apk")
    manifest = subprocess.check_output(
        ["aapt2", "dump", "xmltree", apk, "--file", "AndroidManifest.xml"], text=True
    )
    version = subprocess.check_output(["aapt2", "dump", "badging", apk], text=True).splitlines()[0]
    versions.add(version)
    if not version.startswith(f"package: name='{identity}'"):
        raise SystemExit(f"{flavor}: unexpected package")
    if f'"{identity}.shizuku"' not in manifest or (diagnostic and '"MonoStrip Test"' not in manifest):
        raise SystemExit(f"{flavor}: unexpected provider or label")
    for component in ("Main", "Strip", "LockOverlay", "StopPolling"):
        if f'"{package}.{component}"' not in manifest:
            raise SystemExit(f"{flavor}: missing {component}")
    for item in ("android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
                 "android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.RECEIVE_BOOT_COMPLETED",
                 f"{package}.UpdateJob", f"{package}.UpdateProvider"):
        if (f'"{item}"' in manifest) != (flavor == "github"):
            raise SystemExit(f"{flavor}: unexpected manifest state for {item}")
    with ZipFile(apk) as archive:
        dex = b"".join(archive.read(n) for n in archive.namelist() if n.endswith(".dex"))
        for marker in (b"ProfileCounts", b"Other profiles:", b"failed loads"):
            if (marker in dex) != diagnostic:
                raise SystemExit(f"{flavor}: unexpected profile diagnostics for {marker!r}")
        for marker in (b"Check for updates", b"api.github.com", b"Lokhttp3/", b"Lcom/google/gson/"):
            if (marker in dex) != (flavor == "github"):
                raise SystemExit(f"{flavor}: unexpected updater content for {marker!r}")
if len(versions) != 1:
    raise SystemExit("Release package versions differ")
