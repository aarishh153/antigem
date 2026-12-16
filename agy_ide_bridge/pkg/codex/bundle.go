package codex

import (
	"archive/zip"
	"context"
	"errors"
	"fmt"
	"io"
	"io/fs"
	"os"
	"path/filepath"
	"time"

	"gemini-server/pkg/cliutil"
)

// Only the native ARM64 bridge is given the path of Android's installed APK.
// Never look in shared storage for executable code. Unbundled builds keep apt.
func (m *Manager) installBundledCodex(ctx context.Context, j *installJob, prefix string) (bool, error) {
	name := os.Getenv("OPEN_ARQON_CODEX_APK")
	if name == "" {
		return false, nil
	}
	apk, err := zip.OpenReader(name)
	if err != nil {
		return true, fmt.Errorf("open installed APK: %w", err)
	}
	defer apk.Close()
	src, err := apk.Open("assets/codex-arm64.sh")
	if errors.Is(err, fs.ErrNotExist) {
		return false, nil
	}
	if err != nil {
		return true, err
	}
	defer src.Close()
	j.logf("Preparing Codex from this APK (offline)…")
	out, err := os.CreateTemp(filepath.Join(prefix, "tmp"), "codex-offline-*.sh")
	if err != nil {
		return true, err
	}
	defer os.Remove(out.Name())
	_, copyErr := io.Copy(out, src)
	closeErr := out.Close()
	if err := errors.Join(copyErr, closeErr); err != nil {
		return true, fmt.Errorf("extract Codex installer (check free storage): %w", err)
	}
	install, cancel := context.WithTimeout(ctx, 5*time.Minute)
	defer cancel()
	if err := m.runLogged(install, j, filepath.Join(prefix, "bin", "bash"), out.Name()); err != nil {
		return true, fmt.Errorf("offline Codex installation failed: %w", err)
	}
	launcher := filepath.Join(m.HomeDir, ".local", "bin", "codex")
	if err := m.verifyNativeCodex(ctx, j, launcher); err != nil {
		return true, err
	}
	bin, err := m.ResolveBinary()
	if err != nil {
		return true, err
	}
	if !cliutil.SamePath(bin, launcher) {
		return true, fmt.Errorf("Codex installed at %s, but the selected Codex path is %s", launcher, bin)
	}
	return true, nil
}

// Only retire our own launcher after a verified apt upgrade. Otherwise PATH
// could keep selecting the old CLI, or a failed upgrade could strand the user.
func (m *Manager) retireBundledCodex(j *installJob) {
	link := filepath.Join(m.HomeDir, ".local", "bin", "codex")
	runtime := filepath.Join(m.HomeDir, ".codex", "packages", "open-arqon-0.177.4")
	target, err := os.Readlink(link)
	if err != nil || !cliutil.SamePath(target, filepath.Join(runtime, "launch")) {
		return
	}
	if err := os.Remove(link); err != nil {
		j.logf("Could not retire old Codex launcher: %v", err)
		return
	}
	if err := cliutil.SafeRemoveAll(m.HomeDir, m.termuxPrefix(), runtime); err != nil {
		j.logf("Could not remove old Codex runtime: %v", err)
	}
}
