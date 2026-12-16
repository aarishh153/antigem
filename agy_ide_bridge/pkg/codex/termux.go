package codex

import (
	"context"
	"fmt"
	"os"
	"os/exec"
	"path/filepath"
	"strings"
	"time"
)

// Use the user's apt cache first. If the configured endpoint stalls or its
// index is stale, fetch a signed index from a different Termux endpoint.
// Never change the user's sources, trust settings, or permanent package lists.
var termuxMirrors = []string{
	"https://packages.termux.dev/apt/termux-main",
	"https://mirror.nag.albony.in/termux/termux-main",
	"https://packages-cf.termux.dev/apt/termux-main",
}

func (m *Manager) installNativeCodex(ctx context.Context, j *installJob, prefix string, update bool) error {
	if !update {
		if bundled, err := m.installBundledCodex(ctx, j, prefix); bundled {
			return err
		}
	}
	apt := filepath.Join(prefix, "bin", "apt-get")
	opts := []string{"-o", "Acquire::Retries=0", "-o", "Acquire::http::Timeout=25", "-o", "Acquire::https::Timeout=25", "-o", "DPkg::Lock::Timeout=15", "-o", "Dpkg::Options::=--force-confold"}
	tmp, err := os.MkdirTemp(filepath.Join(prefix, "tmp"), "codex-apt-")
	if err != nil {
		return fmt.Errorf("prepare Codex package lists: %w", err)
	}
	defer os.RemoveAll(tmp)
	parts := filepath.Join(tmp, "sources.list.d")
	if err := os.Mkdir(parts, 0700); err != nil {
		return err
	}
	// Some older bootstraps satisfy codex's unversioned openssl dependency
	// with ABI 3. The Android CLI links to ABI 4. Resolve both in one transaction.
	packages := []string{"install", "codex"}
	for _, name := range []string{"libssl.so.4", "libcrypto.so.4"} {
		if _, err := os.Stat(filepath.Join(prefix, "lib", name)); os.IsNotExist(err) {
			packages = append(packages, "openssl")
			break
		}
	}
	var last error
	for i := 0; i <= len(termuxMirrors); i++ {
		if ctx.Err() != nil {
			return ctx.Err()
		}
		args := opts
		source := "configured Termux repository"
		if i > 0 {
			source = termuxMirrors[i-1]
			lists := filepath.Join(tmp, fmt.Sprintf("lists-%d", i))
			if err := os.MkdirAll(filepath.Join(lists, "partial"), 0700); err != nil {
				return err
			}
			path := filepath.Join(tmp, "main.list")
			if err := os.WriteFile(path, []byte("deb "+source+" stable main\n"), 0600); err != nil {
				return err
			}
			args = append(args, "-o", "Dir::Etc::sourcelist="+path, "-o", "Dir::Etc::sourceparts="+parts,
				"-o", "Dir::State::lists="+lists, "-o", "Dir::Cache::pkgcache=", "-o", "Dir::Cache::srcpkgcache=")
		}
		j.logf("Codex • source %d/%d: %s", i+1, len(termuxMirrors)+1, source)
		if i > 0 || update {
			refresh, cancel := context.WithTimeout(ctx, 75*time.Second)
			last = m.runLogged(refresh, j, apt, append(args, "-o", "APT::Update::Error-Mode=any", "update")...)
			cancel()
			if last != nil {
				j.logf("Could not refresh the package index: %v", last)
				continue
			}
		}
		// Only network operations are retried. Keep apt's normal archives path:
		// Open Arqon's pre-install hook relocates those verified .debs for Android.
		plan := append(args, "-y", "--no-remove")
		if !update {
			plan = append(plan, "--reinstall")
		}
		last = m.fetchCodexPackages(ctx, j, prefix, apt, append(append(plan, "--download-only"), packages...))
		if ctx.Err() != nil {
			return ctx.Err()
		}
		if last != nil {
			j.logf("Download failed on %s: %v", source, last)
			continue
		}
		j.logf("Preparing Codex for Android and installing dependencies…")
		if err := m.runLogged(ctx, j, apt, append(append(plan, "--no-download"), packages...)...); err != nil {
			return fmt.Errorf("could not install the downloaded package (check storage and the apt log above): %w", err)
		}
		if err := m.verifyNativeCodex(ctx, j, filepath.Join(prefix, "bin", "codex")); err != nil {
			return err
		}
		if update {
			m.retireBundledCodex(j)
		}
		return nil
	}
	if ctx.Err() != nil {
		return ctx.Err()
	}
	return fmt.Errorf("Codex download failed on all sources. Check your connection, device clock and storage, then retry: %w", last)
}

// The standard apt progress meter is suppressed without a tty. Sample the
// partial archive directly so even slow links show progress and keep running.
func (m *Manager) fetchCodexPackages(parent context.Context, j *installJob, prefix, apt string, args []string) error {
	ctx, cancel := context.WithCancel(parent)
	defer cancel()
	done := make(chan error, 1)
	go func() { done <- m.runLogged(ctx, j, apt, args...) }()
	ticker := time.NewTicker(3 * time.Second)
	defer ticker.Stop()
	partial := filepath.Join(prefix, "var", "cache", "apt", "archives", "partial")
	var previous int64
	lastChange := time.Now()
	for {
		select {
		case err := <-done:
			return err
		case <-parent.Done():
			cancel()
			<-done
			return parent.Err()
		case now := <-ticker.C:
			// An absent or unreadable cache is not evidence of progress.
			entries, _ := os.ReadDir(partial)
			var size int64
			for _, f := range entries {
				if fi, err := f.Info(); err == nil && fi.Mode().IsRegular() {
					size += fi.Size()
				}
			}
			if size != previous {
				previous, lastChange = size, now
				if size > 0 {
					j.logf("Downloading • %.1f MB in progress", float64(size)/1e6)
				}
			} else if now.Sub(lastChange) >= 75*time.Second {
				cancel()
				if err := <-done; err == nil {
					return nil
				}
				return fmt.Errorf("no download progress for 75 seconds")
			}
		}
	}
}

func (m *Manager) verifyNativeCodex(ctx context.Context, j *installJob, bin string) error {
	verify, cancel := context.WithTimeout(ctx, 20*time.Second)
	defer cancel()
	cmd := m.command(verify, bin, "--version")
	cmd.WaitDelay = 2 * time.Second
	out, err := cmd.Output()
	if err != nil {
		if e, ok := err.(*exec.ExitError); ok {
			j.logf("%s", strings.TrimSpace(string(e.Stderr)))
		}
		return fmt.Errorf("Codex could not start after installation: %w", err)
	}
	version := strings.TrimSpace(string(out))
	if !strings.Contains(strings.ToLower(version), "codex") || !strings.ContainsAny(version, "0123456789") {
		return fmt.Errorf("unexpected Codex version output: %q", version)
	}
	j.logf("Verified %s", version)
	return nil
}
