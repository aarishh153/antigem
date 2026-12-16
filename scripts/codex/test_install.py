"""Run the installer against a disposable host CLI. No phone or network required."""
import hashlib
import os
from pathlib import Path
import subprocess
import tempfile
import unittest


class InstallerTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        work = Path(tmp.name)
        self.home = work / "home"
        self.home.mkdir()
        self.prefix = work / "usr"
        self.prefix.mkdir()
        self.launcher = self.home / ".local/bin/codex"
        self.script = work / "install.sh"
        src = work / "src"
        for folder in ("bin", "lib", "DEBIAN"):
            (src / folder).mkdir(parents=True)
        (src / "DEBIAN/control").write_text(
            "Package: test-codex\nVersion: 1\nArchitecture: all\nMaintainer: Test\nDescription: CLI fixture\n")
        (src / "bin/codex").write_text("""#!/bin/sh
set -eu
test -x "$(dirname "$0")/codex-code-mode-host" || exit 1
test -f "${LD_LIBRARY_PATH%%:*}/libssl.so.4" || exit 1
case "$*" in
    --version) echo 'codex-cli 0.177.4' ;;
    'app-server --help') test "${BROKEN:-}" != 1 ;;
    *) exit 1 ;;
esac
""")
        for name in ("bin/codex-code-mode-host", "lib/libssl.so.4", "lib/libcrypto.so.4"):
            (src / name).touch()
        archive = work / "test.deb"
        subprocess.run(["dpkg-deb", "--root-owner-group", "-b", src, archive], check=True, stdout=subprocess.DEVNULL)
        data = archive.read_bytes()
        header = Path(__file__).with_name("install.sh").read_text()
        header = header.replace("/data/data/open.arqon/files/usr", str(self.prefix))
        header = header.replace("$(uname -m)", "aarch64").replace("#!/system/bin/sh", "#!/bin/sh")
        header = header.replace("@BYTES@", str(len(data))).replace("@DIGEST@", hashlib.sha256(data).hexdigest())
        self.script.write_bytes(header.encode() + data)

    def install(self, **env):
        return subprocess.run(["bash", self.script], capture_output=True, text=True,
                              env={**os.environ, "HOME": str(self.home), "PREFIX": str(self.prefix), **env})

    def test_success_and_repeat(self):
        for _ in range(2):
            result = self.install()
            self.assertEqual(result.returncode, 0, result)
            self.assertTrue(self.launcher.is_symlink())

    def test_extractor_receives_a_real_file(self):
        tools = self.prefix / "bin"
        tools.mkdir()
        wrapper = tools / "dpkg-deb"
        wrapper.write_text("""#!/bin/sh
test -f "$2" || exit 42
exec /usr/bin/dpkg-deb "$@"
""")
        wrapper.chmod(0o700)
        result = self.install(PATH=str(tools) + ":" + os.environ["PATH"])
        self.assertEqual(result.returncode, 0, result)
        self.assertFalse((self.launcher.resolve().parent / "runtime.deb").exists())

    def test_resume_after_interrupted_activation(self):
        self.assertEqual(self.install().returncode, 0)
        self.launcher.unlink()
        result = self.install()
        self.assertEqual(result.returncode, 0, result)
        self.assertTrue(self.launcher.is_symlink())

    def test_repair_only_managed_runtime(self):
        self.assertEqual(self.install().returncode, 0)
        runtime = self.launcher.resolve().parent
        (runtime / "bin/codex-code-mode-host").unlink()
        settings = self.home / ".codex/config.toml"
        settings.write_text("original")
        result = self.install()
        self.assertEqual(result.returncode, 0, result)
        self.assertTrue((runtime / "bin/codex-code-mode-host").is_file())
        self.assertEqual(settings.read_text(), "original")

    def test_unowned_directory_is_preserved(self):
        dest = self.home / ".codex/packages/open-arqon-0.177.4"
        dest.mkdir(parents=True)
        (dest / "file").write_text("user")
        self.assertNotEqual(self.install().returncode, 0)
        self.assertEqual((dest / "file").read_text(), "user")

    def test_damaged_payload(self):
        self.script.write_bytes(self.script.read_bytes()[:-10])
        self.assertIn("Damaged", self.install().stderr)
        self.assertFalse(self.launcher.exists())

    def test_failed_startup(self):
        self.assertNotEqual(self.install(BROKEN="1").returncode, 0)
        self.assertFalse(self.launcher.is_symlink())
        self.assertEqual(list((self.home / ".codex/packages").iterdir()), [])

    def test_leave_user_install_alone(self):
        self.launcher.parent.mkdir(parents=True)
        self.launcher.write_text("user")
        self.assertNotEqual(self.install().returncode, 0)
        self.assertEqual(self.launcher.read_text(), "user")


if __name__ == "__main__":
    unittest.main()
