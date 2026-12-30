"""Check both final release APKs after manifest merging and shrinking."""
import os
from pathlib import Path
import subprocess
from zipfile import ZipFile

aapt = Path(os.environ["ANDROID_HOME"]) / "build-tools/36.0.0/aapt2"
package = "de.therightstuff.monostrip"
versions = set()
for flavor in ("github", "fdroid"):
    apk = Path(f"app/build/outputs/apk/{flavor}/release/app-{flavor}-release-unsigned.apk")
    manifest = subprocess.check_output(
        [aapt, "dump", "xmltree", apk, "--file", "AndroidManifest.xml"], text=True
    )
    version = subprocess.check_output([aapt, "dump", "badging", apk], text=True).splitlines()[0]
    versions.add(version)
    if not version.startswith(f"package: name='{package}'"):
        raise SystemExit(f"{flavor}: unexpected package")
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
        for marker in (b"Check for updates", b"api.github.com", b"Lokhttp3/", b"Lcom/google/gson/"):
            if (marker in dex) != (flavor == "github"):
                raise SystemExit(f"{flavor}: unexpected updater content for {marker!r}")
if len(versions) != 1:
    raise SystemExit("Release package versions differ")
