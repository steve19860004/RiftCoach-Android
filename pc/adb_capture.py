"""Read-only Android screenshot source."""
import shutil
import subprocess

import cv2
import numpy as np


def adb_command(*args, timeout):
    executable = shutil.which("adb")
    if not executable:
        raise RuntimeError("找不到 adb，請安裝 Android Platform Tools 或使用 scrcpy 視窗。")
    result = subprocess.run(
        [executable, *args], capture_output=True, timeout=timeout,
        creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
    )
    if result.returncode:
        raise RuntimeError(result.stderr.decode(errors="replace").strip() or "ADB 讀取失敗")
    return result.stdout


def adb_devices():
    output = adb_command("devices", "-l", timeout=4).decode(errors="replace")
    devices = []
    for line in output.splitlines():
        fields = line.split()
        if len(fields) >= 2 and fields[1] == "device":
            model = next((v[6:] for v in fields[2:] if v.startswith("model:")), "")
            devices.append((fields[0], model))
    return devices


def phone_frame(serial):
    data = adb_command("-s", serial, "exec-out", "screencap", "-p", timeout=8)
    if not data.startswith(bytes.fromhex("89504e470d0a1a0a")):
        raise RuntimeError("手機未回傳有效截圖，請確認裝置已解鎖並授權 USB 偵錯。")
    frame = cv2.imdecode(np.frombuffer(data, np.uint8), cv2.IMREAD_COLOR)
    if frame is None:
        raise RuntimeError("無法解碼手機截圖，請重新開始擷取。")
    return frame
