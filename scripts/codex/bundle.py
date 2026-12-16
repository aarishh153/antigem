"""Build the self-contained Open Arqon ARM64 Codex installer. Requires Linux dpkg-deb."""
import argparse
import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

MIRRORS = (
    "https://packages.termux.dev/apt/termux-main",
    "https://packages-cf.termux.dev/apt/termux-main",
    "https://mirror.nag.albony.in/termux/termux-main",
)
# Pin the original Termux archives, not an unversioned latest binary.
PACKAGES = {
    "c/codex/codex_0.177.4-1_aarch64.deb":
        "d16cb790993dcdd7989a13d0895625eea2e934bb69e0ac0a8d04bbd50bd4ddec",
    "o/openssl/openssl_1:4.1.1_aarch64.deb":
        "7fc9cc8ce4e8212cabb70d782dbfdebffab1a42a5f9aee15b706be19e51a5368",
}
FILES = ("bin/codex", "bin/codex-code-mode-host", "lib/libssl.so.4", "lib/libcrypto.so.4")


def checksum(path):
    with path.open("rb") as file:
        return hashlib.file_digest(file, "sha256").hexdigest()


def fetch(cache, path, digest):
    target = cache / Path(path).name
    if target.exists() and checksum(target) == digest:
        return target
    for mirror in MIRRORS:
        result = subprocess.run(["curl", "-fsSL", "--proto", "=https", "--connect-timeout", "10",
                                 "--max-time", "240", f"{mirror}/pool/main/{path}", "-o", str(target)])
        if result.returncode == 0 and checksum(target) == digest:
            return target
    raise RuntimeError(f"No verified copy of {path}. Review the Termux package pins.")


def build(work, cache, output):
    cache.mkdir(parents=True, exist_ok=True)
    for path, digest in PACKAGES.items():
        deb = fetch(cache, path, digest)
        subprocess.run(["dpkg-deb", "-x", deb, work / "raw"], check=True)
    src = work / "raw/data/data/com.termux/files/usr"
    pkg = work / "bundle"
    for name in FILES:
        data = (src / name).read_bytes()
        if data[:5] != b"\x7fELF\x02" or data[18:20] != b"\xb7\x00" or b"/data/data/com.termux/" not in data:
            raise ValueError(f"Unexpected ARM64 ELF or prefix for {name}")
        dest = pkg / name
        dest.parent.mkdir(exist_ok=True, parents=True)
        dest.write_bytes(data.replace(b"/data/data/com.termux/", b"/data/data/open.arqon/"))
        dest.chmod(0o700)
    for name in ("NOTICE", "LICENSE"):
        shutil.copyfile(src / "share/doc/codex" / name, pkg / name)
    (pkg / "SOURCES").write_text(
        "Codex 0.177.4 (OpenAI) and OpenSSL 4.1.1 (OpenSSL Project), Apache-2.0, see LICENSE.\n"
        "Modified for Open Arqon by relocating Android file paths from com.termux to open.arqon.\n"
        "https://github.com/termux/termux-packages/tree/master/packages/\n" +
        "".join(f"{MIRRORS[0]}/pool/main/{path} SHA256 {sha}\n" for path, sha in PACKAGES.items()))
    (pkg / "DEBIAN").mkdir()
    (pkg / "DEBIAN/control").write_text(
        "Package: open-arqon-codex\nVersion: 0.177.4-1\nArchitecture: aarch64\n"
        "Maintainer: Open Arqon\nDescription: Private Android Codex runtime (extract only)\n")
    # Use the bootstrap's dpkg-deb extractor, without touching its package database.
    payload = work / "payload.deb"
    subprocess.run(["dpkg-deb", "--root-owner-group", "--threads-max=2", "-Zxz", "-z5",
                    "--build", pkg, payload], check=True, env={**os.environ, "SOURCE_DATE_EPOCH": "1700000000"})
    header = Path(__file__).with_name("install.sh").read_text()
    header = header.replace("@BYTES@", str(payload.stat().st_size)).replace("@DIGEST@", checksum(payload))
    output.parent.mkdir(parents=True, exist_ok=True)
    with output.open("wb") as out, payload.open("rb") as archive:
        out.write(header.encode())
        shutil.copyfileobj(archive, out)
    print(f"{checksum(output)}  {output}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path)
    parser.add_argument("--cache", type=Path)
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        build(Path(tmp), args.cache or Path(tmp), args.output)
