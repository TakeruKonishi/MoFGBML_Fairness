"""各データセットのバッチから受け取った設定で Java を起動する共通処理。

Java の検出、入力パスの確認、起動引数の組み立て、並列実行を3本のバッチで共有する。
実験ごとの MOP、シード、データ、メモリ、並列数、出力先は各 *_bat.py の設定欄で指定する。
このファイルの既定値は、呼び出し側から指定を省略した場合に使う。
別の PC へ移すときは、このファイルも各 *_bat.py と同じフォルダに配置する。
"""

import os
import shutil
import subprocess
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path


PROJECT = Path(__file__).resolve().parent


def java_executable():
    if os.environ.get("JAVA_HOME"):
        return str(Path(os.environ["JAVA_HOME"]) / "bin" / "java")
    java = shutil.which("java")
    if not java:
        raise FileNotFoundError("Set JAVA_HOME or add java to PATH")
    if os.name == "nt" and Path(java).parent.name.lower() == "javapath":
        # Use the installed JDK directly when PATH points to the Oracle launcher shim.
        import winreg

        try:
            with winreg.OpenKey(winreg.HKEY_LOCAL_MACHINE, r"SOFTWARE\JavaSoft\JDK") as jdk:
                version = winreg.QueryValueEx(jdk, "CurrentVersion")[0]
                with winreg.OpenKey(jdk, version) as installed:
                    home = winreg.QueryValueEx(installed, "JavaHome")[0]
            executable = Path(home) / "bin" / "java.exe"
            if executable.is_file():
                return str(executable)
        except OSError:
            pass
    return java


def detection_async(request):
    work_dir = Path(request.get("workDir", PROJECT)).expanduser().resolve()
    files = {}
    for key in ("jarFile", "trainFile", "testFile"):
        files[key] = work_dir / Path(request[key]).expanduser()
        if not files[key].is_file():
            raise FileNotFoundError(files[key])
    args = [
        request.get("java") or java_executable(),
        "-Xms" + str(request.get("initialHeap", "1g")),
        "-Xmx" + str(request.get("maxHeap", "8g")), "-jar", str(files["jarFile"]),
        request["dataset"], request.get("algorithmID") or request["algroithmID"],
        request["experimentID"], str(request["parallelCores"]), str(files["trainFile"]),
        str(files["testFile"]), str(request["mopIndex"]), str(request["seed"]),
        str(request["sensitiveIndex"]),
    ]
    if request.get("binaryGroupInput", False):
        args.append("binary-group")
    return subprocess.run(args, cwd=work_dir, check=True)


def detection_async_parallel(requests, max_workers=None):
    # None uses Python's default, matching ThreadPoolExecutor() with no arguments.
    with ThreadPoolExecutor(max_workers=max_workers) as executor:
        return list(executor.map(detection_async, requests))
