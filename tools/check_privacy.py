"""Check a release candidate's Git index. Print only rule names and the affected file number."""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
BANNED_NAMES = re.compile(
    r"(^|/)(?:错误报告[^/]*|PCL[^/]*\.txt|启动脚本.*\.bat|游戏崩溃前的输出.*|crash-.*\.txt|"
    r"\.minecraft|saves|logs|playerdata|crash-reports|usercache\.json|ops\.json|whitelist\.json|"
    r"banned-.*\.json|servers\.dat.*|server\.properties|options\.txt|launcher_.*\.json|"
    r"\.env(?!\.example$)(?:\..*)?|.*\.(?:log|log\.gz|zip|rar|7z|dmp|jfr|hprof|bundle|p12|pfx|keystore|jks|pem|key))(/|$)", re.I
)
RULES = {
    "private contact": rb"(?i)(?:\d{5,12}@qq\.com|\bQQ[^\r\n\d]{0,28}\d{5,12}\b|space\.bilibili\.com/\d+)",
    "personal path": rb"(?i)(?:[a-z]:[\\/]+(?:users|documents and settings)[\\/]+[^\\/\s]+|/(?:Users|home)/[\w.\x80-\xff-]+/|[d-z]:[\\/]+[a-z]+\d*[\\/]+[\x80-\xff]{3,})",
    "launcher argument": rb"(?i)--(?:uuid|accessToken|username|xuid)\s+[\w.-]{4,}",
    "personal key": rb"-----BEGIN (?:RSA |OPENSSH |EC )?PRIVATE KEY-----|github_pat_[a-zA-Z0-9_]{60,}|gh[pousr]_[A-Za-z0-9]{30,}",
    "game identity": rb"(?i)(?:player|profile|uuid|clienttoken)[^\r\n]{0,30}\b[a-f0-9]{8}(?:-?[a-f0-9]{4}){3}-?[a-f0-9]{12}\b",
}
PATTERNS = {rule: re.compile(pattern) for rule, pattern in RULES.items()}


def git(*args, data=None):
    return subprocess.check_output(["git", "-C", str(ROOT), *args], input=data)


def check():
    entries = []
    for line in git("ls-files", "--stage", "-z").split(b"\0"):
        if not line:
            continue
        info, path = line.split(b"\t", 1)
        mode, oid, stage = info.split()
        if stage != b"0" or mode == b"160000":
            sys.exit("Resolve conflicts and review any submodule before publishing.")
        entries.append((path.decode("utf-8"), oid))
    bad = 0
    for index, (name, oid) in enumerate(entries, 1):
        if BANNED_NAMES.search(name):
            print(f"Tracked entry {index}: local file type")
            bad += 1
    # Images, videos and third-party binaries need a separate release review.
    ids = {}
    for index, (name, oid) in enumerate(entries, 1):
        if not name.lower().endswith((".png", ".jpg", ".webp", ".mp4", ".jar")):
            ids.setdefault(oid, index)
    stream = git("cat-file", "--batch", data=b"".join(oid + b"\n" for oid in ids))
    pos = 0
    for oid, index in ids.items():
        end = stream.index(b"\n", pos)
        obj, kind, size = stream[pos:end].split()
        if obj != oid or kind != b"blob":
            sys.exit("Incomplete Git object scan.")
        pos = end + 1
        content = stream[pos:pos + int(size)]
        pos += int(size) + 1
        for rule, pattern in PATTERNS.items():
            if pattern.search(content):
                print(f"Tracked entry {index}: {rule}")
                bad += 1
    if bad:
        sys.exit("Review the flagged staged entries locally with git ls-files. Never paste their contents into CI logs.")
    print(f"Reviewed {len(entries)} tracked entries for common privacy mistakes.")


if __name__ == "__main__":
    check()
