//go:build unix

package codex

import (
	"archive/zip"
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func bundleFixture(t *testing.T, script string) (string, *Manager, *installJob) {
	t.Helper()
	prefix, m, j := aptFixture(t, "exit 100")
	t.Setenv("HOME", m.HomeDir)
	t.Setenv("PATH", filepath.Join(m.HomeDir, ".local/bin")+":"+os.Getenv("PATH"))
	if err := os.Symlink("/bin/bash", filepath.Join(prefix, "bin/bash")); err != nil {
		t.Fatal(err)
	}
	apk := filepath.Join(prefix, "base.apk")
	f, err := os.Create(apk)
	if err != nil {
		t.Fatal(err)
	}
	z := zip.NewWriter(f)
	if script != "" {
		w, err := z.Create("assets/codex-arm64.sh")
		if err != nil {
			t.Fatal(err)
		}
		if _, err := w.Write([]byte(script)); err != nil {
			t.Fatal(err)
		}
	}
	if err := z.Close(); err != nil {
		t.Fatal(err)
	}
	if err := f.Close(); err != nil {
		t.Fatal(err)
	}
	t.Setenv("OPEN_ARQON_CODEX_APK", apk)
	return prefix, m, j
}

func TestOfflineFirstInstall(t *testing.T) {
	prefix, m, j := bundleFixture(t, `set -eu
mkdir -p "$HOME/.local/bin"
printf '#!/bin/sh\necho codex-cli 0.177.4\n' > "$HOME/.local/bin/codex"
chmod 700 "$HOME/.local/bin/codex"`)
	if err := m.installNativeCodex(t.Context(), j, prefix, false); err != nil {
		t.Fatal(err, j.Log.String())
	}
	if _, err := os.Stat(filepath.Join(prefix, "trace")); !os.IsNotExist(err) {
		t.Fatal("contacted apt")
	}
	if !strings.Contains(j.Log.String(), "Verified codex-cli") {
		t.Fatal(j.Log.String())
	}
	if files, err := os.ReadDir(filepath.Join(prefix, "tmp")); err != nil || len(files) != 0 {
		t.Fatal("installer left behind")
	}
}

func TestBundleFailureIsNotSuccessOrAnEndlessRetry(t *testing.T) {
	for _, script := range []string{"exit 0", "exit 9"} {
		prefix, m, j := bundleFixture(t, script)
		if err := m.installNativeCodex(t.Context(), j, prefix, false); err == nil {
			t.Fatal("reported success")
		}
		if _, err := os.Stat(filepath.Join(prefix, "trace")); !os.IsNotExist(err) {
			t.Fatal("retried apt")
		}
	}
}

func TestMissingAdvertisedBundleNeverHangsOnApt(t *testing.T) {
	prefix, m, j := bundleFixture(t, "")
	if err := m.installNativeCodex(t.Context(), j, prefix, false); err == nil {
		t.Fatal("reported success")
	}
	if _, err := os.Stat(filepath.Join(prefix, "trace")); !os.IsNotExist(err) {
		t.Fatal("started apt instead of reporting a missing asset")
	}
}

func TestUnbundledBuildFallsBackToApt(t *testing.T) {
	prefix, m, j := bundleFixture(t, "")
	t.Setenv("OPEN_ARQON_CODEX_APK", "")
	if err := m.installNativeCodex(t.Context(), j, prefix, false); err == nil {
		t.Fatal("reported success")
	}
	if _, err := os.Stat(filepath.Join(prefix, "trace")); err != nil {
		t.Fatal("missed apt fallback")
	}
}

func TestTermuxUpdateKeepsOfflineCopyUntilVerified(t *testing.T) {
	for _, broken := range []bool{true, false} {
		prefix, m, j := aptFixture(t, "exit 0")
		launcher := filepath.Join(m.HomeDir, ".local", "bin", "codex")
		old := filepath.Join(m.HomeDir, ".codex", "packages", "open-arqon-0.177.4", "launch")
		for _, file := range []string{launcher, old} {
			if err := os.MkdirAll(filepath.Dir(file), 0700); err != nil {
				t.Fatal(err)
			}
		}
		if err := os.WriteFile(old, []byte("#!/bin/sh\necho codex-cli 0.177.4\n"), 0700); err != nil {
			t.Fatal(err)
		}
		if err := os.Symlink(old, launcher); err != nil {
			t.Fatal(err)
		}
		if !broken {
			if err := os.WriteFile(filepath.Join(prefix, "bin", "codex"), []byte("#!/bin/sh\necho codex-cli 0.178.0\n"), 0700); err != nil {
				t.Fatal(err)
			}
		}
		err := m.installNativeCodex(t.Context(), j, prefix, true)
		if (err != nil) != broken {
			t.Fatal(err)
		}
		for _, p := range []string{launcher, old} {
			if _, e := os.Lstat(p); (e == nil) != broken {
				t.Fatalf("unexpected path after update %s: %v", p, e)
			}
		}
	}
}

func TestRestoredBundleWithMissingHelperIsRepairable(t *testing.T) {
	_, m, _ := bundleFixture(t, "")
	dir := filepath.Join(m.HomeDir, ".codex/packages/open-arqon-0.177.4")
	link := filepath.Join(m.HomeDir, ".local/bin/codex")
	for _, path := range []string{filepath.Dir(link), filepath.Join(dir, "bin"), filepath.Join(dir, "lib")} {
		if err := os.MkdirAll(path, 0700); err != nil {
			t.Fatal(err)
		}
	}
	for _, file := range []string{"launch", "lib/libssl.so.4", "lib/libcrypto.so.4"} {
		if err := os.WriteFile(filepath.Join(dir, file), nil, 0700); err != nil {
			t.Fatal(err)
		}
	}
	if err := os.Symlink(filepath.Join(dir, "launch"), link); err != nil {
		t.Fatal(err)
	}
	if !m.incompleteBundle(link, "0.177.4") {
		t.Fatal("missing code-mode host not detected")
	}
	if err := os.WriteFile(filepath.Join(dir, "bin", codeModeHostName), nil, 0700); err != nil {
		t.Fatal(err)
	}
	if m.incompleteBundle(link, "0.177.4") || !m.incompleteBundle(link, "") {
		t.Fatal("runtime health check failed")
	}
	if m.incompleteBundle("/unrelated/cli", "") {
		t.Fatal("unrelated CLI treated as bundle")
	}
}
