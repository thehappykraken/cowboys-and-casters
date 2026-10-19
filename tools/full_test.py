#!/usr/bin/env python3
"""Build FORAGER and smoke-test it inside a disposable Paper server."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import platform
import queue
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.request
import urllib.parse
import zipfile
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
USER_AGENT = "FORAGER-Paper-TestHarness/1.0 (https://github.com/thehappykraken/cowboys-and-casters)"


def run(command: list[str], *, cwd: Path = ROOT) -> None:
    print("+", " ".join(command), flush=True)
    subprocess.run(command, cwd=cwd, check=True)


def require_java_25() -> None:
    completed = subprocess.run(["java", "-version"], text=True, capture_output=True)
    output = completed.stderr + completed.stdout
    match = re.search(r'version "(\d+)', output)
    if completed.returncode or not match or int(match.group(1)) < 25:
        raise RuntimeError("The full test requires Java 25 or newer. Detected:\n" + output.strip())


def validate_zip(path: Path) -> None:
    if not path.is_file():
        raise RuntimeError(f"Missing build artifact: {path}")
    with zipfile.ZipFile(path) as archive:
        bad = archive.testzip()
        if bad:
            raise RuntimeError(f"Corrupt ZIP member in {path.name}: {bad}")
        names = set(archive.namelist())
        if "pack.mcmeta" not in names:
            raise RuntimeError(f"{path.name} does not have pack.mcmeta at its root")


def latest_artifact(directory: Path, pattern: str) -> Path:
    matches = sorted(directory.glob(pattern), key=lambda path: path.stat().st_mtime, reverse=True)
    if not matches:
        raise RuntimeError(f"No artifact matched {directory / pattern}")
    return matches[0]


def download_paper(version: str, cache: Path) -> Path:
    cache.mkdir(parents=True, exist_ok=True)
    endpoint = f"https://fill.papermc.io/v3/projects/paper/versions/{version}/builds"
    request = urllib.request.Request(endpoint, headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
    with urllib.request.urlopen(request, timeout=60) as response:
        payload = json.load(response)
    builds = payload if isinstance(payload, list) else payload.get("builds", [])
    stable = [build for build in builds if str(build.get("channel", "")).upper() == "STABLE"]
    if not stable:
        raise RuntimeError(f"Paper has no stable build for Minecraft {version}")
    build = stable[0]
    download = build.get("downloads", {}).get("server:default", {})
    url = download.get("url")
    expected = download.get("checksums", {}).get("sha256")
    name = download.get("name") or f"paper-{version}-{build.get('id', 'stable')}.jar"
    if not url or not expected:
        raise RuntimeError("Paper downloads API did not return a server URL and SHA-256")
    destination = cache / name
    if destination.is_file() and sha256(destination) == expected:
        print(f"Using cached {destination.name}")
        return destination
    temporary = destination.with_suffix(".download")
    request = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    print(f"Downloading official Paper {version} stable build {build.get('id', '?')}")
    with urllib.request.urlopen(request, timeout=180) as response, temporary.open("wb") as output:
        shutil.copyfileobj(response, output)
    actual = sha256(temporary)
    if actual != expected:
        temporary.unlink(missing_ok=True)
        raise RuntimeError(f"Paper SHA-256 mismatch: expected {expected}, got {actual}")
    temporary.replace(destination)
    return destination


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def prepare_server(runtime: Path, paper: Path, plugin: Path, datapack: Path) -> None:
    if runtime.exists():
        shutil.rmtree(runtime)
    (runtime / "plugins").mkdir(parents=True)
    (runtime / "world" / "datapacks").mkdir(parents=True)
    shutil.copy2(paper, runtime / "paper.jar")
    shutil.copy2(plugin, runtime / "plugins" / plugin.name)
    shutil.copy2(datapack, runtime / "world" / "datapacks" / datapack.name)
    (runtime / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (runtime / "server.properties").write_text(
        "\n".join(
            [
                "online-mode=false",
                "enforce-secure-profile=false",
                "level-name=world",
                "level-type=minecraft:normal",
                "generate-structures=true",
                "spawn-protection=0",
                "view-distance=4",
                "simulation-distance=4",
                "max-players=2",
                "motd=FORAGER automated smoke test",
            ]
        )
        + "\n",
        encoding="utf-8",
    )


def smoke_test(runtime: Path, timeout: int) -> None:
    log_path = runtime / "forager-smoke.log"
    command = ["java", "-Xms512M", "-Xmx2G", "-Dcom.mojang.eula.agree=true"]
    proxy = urllib.parse.urlparse(os.environ.get("HTTPS_PROXY", os.environ.get("https_proxy", "")))
    if proxy.hostname:
        command.extend([f"-Dhttps.proxyHost={proxy.hostname}", f"-Dhttps.proxyPort={proxy.port or 8080}",
                        f"-Dhttp.proxyHost={proxy.hostname}", f"-Dhttp.proxyPort={proxy.port or 8080}"])
    command.extend(["-jar", "paper.jar", "--nogui"])
    print("+", " ".join(command), flush=True)
    process = subprocess.Popen(
        command,
        cwd=runtime,
        stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        text=True,
        bufsize=1,
    )
    lines: queue.Queue[str | None] = queue.Queue()

    def capture() -> None:
        assert process.stdout is not None
        with log_path.open("w", encoding="utf-8") as log:
            for line in process.stdout:
                print(line, end="")
                log.write(line)
                log.flush()
                lines.put(line)
        lines.put(None)

    thread = threading.Thread(target=capture, daemon=True)
    thread.start()
    enabled = False
    ready = False
    result = None
    deadline = time.monotonic() + timeout
    try:
        while time.monotonic() < deadline and not ready:
            line = next_line(lines, process, deadline)
            enabled |= "FORAGER Paper" in line and "enabled" in line
            ready |= re.search(r"Done \(.+\)! For help", line) is not None
        if not ready:
            raise RuntimeError("Paper did not finish starting before the timeout")
        if not enabled:
            raise RuntimeError("Paper started, but FORAGER did not log a successful enable")

        send(process, "forager doctor")
        registered = set()
        diagnostic_deadline = min(deadline, time.monotonic() + 45)
        while time.monotonic() < diagnostic_deadline and len(registered) < 4:
            line = next_line(lines, process, diagnostic_deadline)
            match = re.search(r"(OK|MISSING) structure registry forager:([a-z_]+)", line)
            if match:
                if match.group(1) != "OK":
                    raise RuntimeError("Paper did not load FORAGER structure " + match.group(2))
                registered.add(match.group(2))
        if len(registered) != 4:
            raise RuntimeError("The deployment check did not report all four structures")

        send(process, "forager selftest")
        command_deadline = min(deadline, time.monotonic() + 90)
        while time.monotonic() < command_deadline:
            line = next_line(lines, process, command_deadline)
            match = re.search(r"FORAGER_SELFTEST_RESULT=(PASS|FAIL) checks=(\d+) failures=(\d+) warnings=(\d+)", line)
            if match:
                result = match.groups()
                break
        if result is None:
            raise RuntimeError("The FORAGER self-test did not return a result")
        if result[0] != "PASS":
            raise RuntimeError(f"The FORAGER self-test failed with {result[2]} failure(s)")
        if int(result[1]) < 200:
            raise RuntimeError(f"The FORAGER self-test executed only {result[1]} checks; expected at least 200")

        send(process, "forager doctor worldgen")
        assembled = {}
        assembly_deadline = min(deadline, time.monotonic() + 150)
        while time.monotonic() < assembly_deadline and len(assembled) < 2:
            line = next_line(lines, process, assembly_deadline)
            match = re.search(r"forager:(aurelian_sunroad_shrine|grand_arcanum_deepvault) near X .*pieces visible in start chunk: (\d+)", line)
            if match:
                assembled[match.group(1)] = int(match.group(2))
            elif "NOT FOUND within 192 chunks" in line:
                raise RuntimeError("Worldgen diagnosis failed: " + line.strip())
        if len(assembled) != 2 or any(count <= 0 for count in assembled.values()):
            raise RuntimeError("Structure pieces were not assembled in a normal world: " + str(assembled))

        for structure in ("aurelian_sunroad_shrine", "grand_arcanum_deepvault"):
            send(process, "locate structure forager:" + structure)
            locate_deadline = min(deadline, time.monotonic() + 100)
            found = False
            while time.monotonic() < locate_deadline:
                line = next_line(lines, process, locate_deadline)
                if "Could not find" in line or "Unknown structure" in line:
                    raise RuntimeError("World generation could not locate " + structure + ": " + line.strip())
                if "nearest" in line.lower() and "[" in line and "]" in line:
                    found = True
                    break
            if not found:
                raise RuntimeError("Timed out locating generated structure " + structure)

        log_text = log_path.read_text(encoding="utf-8")
        if "Couldn't load tag" in log_text or "Error reading pack metadata" in log_text:
            raise RuntimeError("Datapack registry or pack.mcmeta error during Paper startup; inspect " + str(log_path))

        send(process, "save-all")
        send(process, "stop")
        return_code = process.wait(timeout=60)
        if return_code != 0:
            raise RuntimeError(f"Paper exited with status {return_code}")
        if list(runtime.glob("crash-reports/*")):
            raise RuntimeError("Paper generated a crash report")
        print(f"FORAGER runtime smoke test passed: {result[1]} checks, {result[3]} warning(s)")
    finally:
        if process.poll() is None:
            try:
                send(process, "stop")
                process.wait(timeout=20)
            except Exception:
                process.kill()
        thread.join(timeout=5)


def next_line(lines: queue.Queue[str | None], process: subprocess.Popen[str], deadline: float) -> str:
    remaining = max(0.1, min(2.0, deadline - time.monotonic()))
    try:
        line = lines.get(timeout=remaining)
    except queue.Empty:
        if process.poll() is not None:
            raise RuntimeError(f"Paper stopped unexpectedly with status {process.returncode}")
        return ""
    if line is None:
        raise RuntimeError(f"Paper output closed unexpectedly with status {process.poll()}")
    return line


def send(process: subprocess.Popen[str], command: str) -> None:
    if process.stdin is None:
        raise RuntimeError("Paper console input is unavailable")
    process.stdin.write(command + "\n")
    process.stdin.flush()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--paper-version", default="26.2")
    parser.add_argument("--paper-jar", type=Path, help="Use an existing Paper server JAR instead of downloading one")
    parser.add_argument("--skip-build", action="store_true", help="Use artifacts already present under build/")
    parser.add_argument("--timeout", type=int, default=360, help="Server startup timeout in seconds")
    parser.add_argument("--keep-runtime", action="store_true", help="Keep build/paper-smoke after a successful test")
    args = parser.parse_args()

    require_java_25()
    run([sys.executable, "tools/validate_paper_port.py"])
    if not args.skip_build:
        wrapper = "gradlew.bat" if platform.system() == "Windows" else "./gradlew"
        run([wrapper, "clean", "test", "build", "--stacktrace"])

    plugin = latest_artifact(ROOT / "build" / "libs", "forager-paper-*.jar")
    resource_pack = latest_artifact(ROOT / "build" / "distributions", "forager-resource-pack-*.zip")
    datapack = latest_artifact(ROOT / "build" / "distributions", "forager-datapack-*.zip")
    validate_zip(resource_pack)
    validate_zip(datapack)
    if not plugin.is_file() or plugin.stat().st_size < 10_000:
        raise RuntimeError("Plugin JAR is missing or unexpectedly small")

    paper = args.paper_jar.resolve() if args.paper_jar else download_paper(args.paper_version, ROOT / ".paper-test-cache")
    if not paper.is_file():
        raise RuntimeError(f"Paper JAR does not exist: {paper}")
    runtime = ROOT / "build" / "paper-smoke"
    prepare_server(runtime, paper, plugin, datapack)
    smoke_test(runtime, args.timeout)
    if not args.keep_runtime:
        shutil.rmtree(runtime)
    print("FULL FORAGER TEST PASSED")
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except (RuntimeError, subprocess.CalledProcessError, OSError, zipfile.BadZipFile) as exception:
        print(f"FULL FORAGER TEST FAILED: {exception}", file=sys.stderr)
        raise SystemExit(1)
