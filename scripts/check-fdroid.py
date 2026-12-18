"""Check the unsigned candidate with Android build tools. This is not the F-Droid scanner."""
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

apk = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(
    "android/app/build/outputs/apk/release/app-release-unsigned.apk"
)
tools = Path(os.environ["ANDROID_HOME"]) / "build-tools" / "37.0.0"
aapt = tools / ("aapt.exe" if os.name == "nt" else "aapt")
badging = subprocess.check_output([aapt, "dump", "badging", apk], encoding="utf-8")
permissions = subprocess.check_output([aapt, "dump", "permissions", apk], encoding="utf-8")
print(badging.splitlines()[0])
print(permissions)


def require(condition, message):
    if not condition:
        raise SystemExit(message)


require("package: name='io.github.rajasherafgun.soundvault'" in badging, "Wrong application ID")
require("versionCode='1' versionName='1.0.0'" in badging, "Unexpected release version")
for permission in ("SYSTEM_ALERT_WINDOW", "READ_EXTERNAL_STORAGE", "VIBRATE"):
    require("android.permission." + permission not in permissions, permission)
require("WRITE_EXTERNAL_STORAGE' maxSdkVersion='28'" in permissions, "Legacy storage scope")
require("FOREGROUND_SERVICE_DATA_SYNC" in permissions, "Missing foreground service permission")

with zipfile.ZipFile(apk) as archive:
    dex = [archive.read(n) for n in archive.namelist() if re.fullmatch(r"classes\d*\.dex", n)]
    require(any(b"Using the bundled download engine" in d for d in dex), "Missing bundled engine")
    for marker in (b"Checking for updates", b"Lexpo/modules/devlauncher/", b"Lcom/google/firebase/analytics/"):
        require(not any(marker in d for d in dex), f"Review unexpected DEX marker {marker!r}")
    for abi in ("arm64-v8a", "x86_64"):
        for name in ("ffmpeg", "python", "qjs"):
            require(f"lib/{abi}/lib{name}.so" in archive.namelist(), f"Missing {name} for {abi}")
    require(not any(n.endswith((".RSA", ".DSA", ".EC")) for n in archive.namelist()), "Signed archive")
signer = tools / ("apksigner.bat" if os.name == "nt" else "apksigner")
result = subprocess.run([signer, "verify", apk], capture_output=True, text=True)
require(result.returncode != 0 and "DOES NOT VERIFY" in result.stderr + result.stdout,
        "Expected an unsigned APK. Check apksigner and the release signing configuration.")
print("Sound Vault candidate checks passed.")
