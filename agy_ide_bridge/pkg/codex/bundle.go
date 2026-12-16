package codex

import (
	"archive/zip"
	"context"
	"errors"
	"fmt"
	"io"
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
	if err != nil {
		return true, fmt.Errorf("read the offline Codex package from the installed APK: %w", err)
	}
	defer src.Close()
	j.logf("Preparing Codex from this APK (offline)…")
	tmp, err := os.MkdirTemp(filepath.Join(prefix, "tmp"), "codex-offline-")
	if err != nil {
		return true, err
	}
	defer os.RemoveAll(tmp)
	out, err := os.OpenFile(filepath.Join(tmp, "install.sh"), os.O_WRONLY|os.O_CREATE|os.O_EXCL, 0600)
	if err != nil {
		return true, err
	}
	_, copyErr := io.Copy(out, src)
	closeErr := out.Close()
	if err := errors.Join(copyErr, closeErr); err != nil {
		return true, fmt.Errorf("extract Codex installer (check free storage): %w", err)
	}
	install, cancel := context.WithTimeout(ctx, 5*time.Minute)
	defer cancel()
	env := []string{"HOME=" + m.HomeDir, "PREFIX=" + prefix, "PATH=" + filepath.Join(prefix, "bin") + ":/system/bin:" + os.Getenv("PATH"), "BASH_ENV="}
	if err := m.runLoggedEnv(install, j, env, filepath.Join(prefix, "bin", "bash"), out.Name(), tmp); err != nil {
		if install.Err() != nil {
			return true, fmt.Errorf("Codex setup timed out. Check free storage and retry: %w", install.Err())
		}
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

// A managed launcher can survive a restore without the host or its private libraries.
// In that case show Install again instead of trying to update via apt.
func (m *Manager) incompleteBundle(bin, version string) bool {
	if os.Getenv("OPEN_ARQON_CODEX_APK") == "" {
		return false
	}
	dir := filepath.Join(m.HomeDir, ".codex", "packages", "open-arqon-0.177.4")
	target, err := os.Readlink(bin)
	if err != nil || !cliutil.SamePath(target, filepath.Join(dir, "launch")) {
		return false
	}
	return version == "" || !isExecutable(filepath.Join(dir, "bin", codeModeHostName)) ||
		!cliutil.Exists(filepath.Join(dir, "lib", "libssl.so.4")) || !cliutil.Exists(filepath.Join(dir, "lib", "libcrypto.so.4"))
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
