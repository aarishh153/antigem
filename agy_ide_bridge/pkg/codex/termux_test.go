//go:build unix

package codex

import (
	"context"
	"errors"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

// Use a disposable prefix so the tests never touch a host package database.
func aptFixture(t *testing.T, script string) (string, *Manager, *installJob) {
	t.Helper()
	prefix := t.TempDir()
	for _, d := range []string{"bin", "tmp", "etc/apt", "var/cache/apt/archives/partial"} {
		if err := os.MkdirAll(filepath.Join(prefix, d), 0700); err != nil {
			t.Fatal(err)
		}
	}
	t.Setenv("PREFIX", prefix)
	for name, body := range map[string]string{
		"bin/apt-get":          "#!/bin/sh\nset -eu\necho \"$*\" >> \"$PREFIX/trace\"\n" + script,
		"etc/apt/sources.list": "unchanged",
	} {
		if err := os.WriteFile(filepath.Join(prefix, name), []byte(body), 0700); err != nil {
			t.Fatal(err)
		}
	}
	return prefix, NewManager(prefix, "", ""), &installJob{}
}

func TestTermuxMirrorRetryAndVerification(t *testing.T) {
	prefix, m, j := aptFixture(t, `
case "$*" in
 *Dir::Etc::sourcelist=*) ;;
 *) echo 'Ign:1 packages-cf.termux.dev';exit 100;;
esac
for a in "$@";do
 case "$a" in Dir::Etc::sourcelist=*) grep -q '^deb https://packages.termux.dev/apt/termux-main stable main$' "${a#*=}" ;;esac
done
case "$*" in
 *update*) exit 0;;
 *--download-only*) echo 'Get:1 codex [88.1 MB]';exit 0;;
 *--no-download*) printf '#!/bin/sh\necho codex-cli 0.177.4\n' > "$PREFIX/bin/codex";chmod +x "$PREFIX/bin/codex";;
 *) exit 1;;
esac`)
	if err := m.installNativeCodex(t.Context(), j, prefix, false); err != nil {
		t.Fatal(err, j.Log.String())
	}
	raw, _ := os.ReadFile(filepath.Join(prefix, "trace"))
	s := string(raw)
	if strings.Count(s, "install codex openssl") != 3 || strings.Count(s, "--download-only") != 2 || strings.Count(s, "--no-download") != 1 || strings.Contains(s, "--allow-unauthenticated") || !strings.Contains(j.Log.String(), "0.177.4") {
		t.Fatalf("trace %s, log %s", s, j.Log.String())
	}
	old, _ := os.ReadFile(filepath.Join(prefix, "etc/apt/sources.list"))
	dirs, _ := os.ReadDir(filepath.Join(prefix, "tmp"))
	if string(old) != "unchanged" || len(dirs) > 0 {
		t.Fatal("mirror configuration leaked")
	}
}

func TestTermuxNoFalseSuccess(t *testing.T) {
	for _, tc := range []struct{ name, script string }{
		{"missing", "exit 0"},
		{"broken", `printf '#!/bin/sh\nexit 2\n' > "$PREFIX/bin/codex";chmod +x "$PREFIX/bin/codex"`},
		{"dpkg-failure", `case "$*" in *--no-download*) exit 2;;esac`},
	} {
		t.Run(tc.name, func(t *testing.T) {
			prefix, m, j := aptFixture(t, tc.script)
			if m.installNativeCodex(t.Context(), j, prefix, false) == nil {
				t.Fatal("reported success")
			}
			raw, _ := os.ReadFile(filepath.Join(prefix, "trace"))
			if strings.Count(string(raw), "--no-download") != 1 || strings.Contains(string(raw), "sourcelist=") {
				t.Fatal("replayed an installation failure")
			}
		})
	}
}

func TestTermuxExhaustedMirrors(t *testing.T) {
	prefix, m, j := aptFixture(t, "exit 100")
	if m.installNativeCodex(t.Context(), j, prefix, true) == nil {
		t.Fatal("reported success")
	}
	raw, _ := os.ReadFile(filepath.Join(prefix, "trace"))
	if !strings.Contains(string(raw), "update") || strings.Contains(string(raw), "--no-download") {
		t.Fatal(string(raw))
	}
}

func TestTermuxCancelsDownloadTree(t *testing.T) {
	prefix, m, j := aptFixture(t, "sleep 30")
	ctx, cancel := context.WithTimeout(context.Background(), 250*time.Millisecond)
	defer cancel()
	start := time.Now()
	err := m.installNativeCodex(ctx, j, prefix, false)
	if !errors.Is(err, context.DeadlineExceeded) || time.Since(start) > 4*time.Second {
		t.Fatalf("timeout failed %v", err)
	}
}

func TestTermuxKeepExistingOpenSSL(t *testing.T) {
	prefix, m, j := aptFixture(t, "exit 100")
	if err := os.Mkdir(filepath.Join(prefix, "lib"), 0700); err != nil {
		t.Fatal(err)
	}
	for _, name := range []string{"libssl.so.4", "libcrypto.so.4"} {
		if err := os.WriteFile(filepath.Join(prefix, "lib", name), nil, 0600); err != nil {
			t.Fatal(err)
		}
	}
	_ = m.installNativeCodex(t.Context(), j, prefix, false)
	trace, _ := os.ReadFile(filepath.Join(prefix, "trace"))
	if strings.Contains(string(trace), "openssl") || !strings.Contains(string(trace), "install codex") {
		t.Fatal(string(trace))
	}
}

func TestTermuxUpdateDoesNotReinstallCurrentVersion(t *testing.T) {
	prefix, m, j := aptFixture(t, "exit 0")
	if err := os.WriteFile(filepath.Join(prefix, "bin", "codex"), []byte("#!/bin/sh\necho codex-cli 0.177.4\n"), 0700); err != nil {
		t.Fatal(err)
	}
	if err := m.installNativeCodex(t.Context(), j, prefix, true); err != nil {
		t.Fatal(err)
	}
	trace, _ := os.ReadFile(filepath.Join(prefix, "trace"))
	if strings.Contains(string(trace), "--reinstall") || !strings.Contains(string(trace), "update") || !strings.Contains(j.Log.String(), "Verified codex-cli") {
		t.Fatal(string(trace))
	}
}
