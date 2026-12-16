#!/data/data/open.arqon/files/usr/bin/bash
set -euo pipefail
umask 077
fail() { echo "Codex: $*" >&2; exit 1; }
case "${PREFIX:-}" in
    /data/data/open.arqon/files/usr|/data/user/0/open.arqon/files/usr) ;;
    *) fail "This installer requires Open Arqon's local Android environment." ;;
esac
[[ $HOME -ef "$PREFIX/../home" ]] || fail "Expected the local Open Arqon home folder."
case "$(uname -m)" in aarch64|arm64) ;; *) fail "An ARM64 device is required." ;; esac
packages="$HOME/.codex/packages"
launcher="$HOME/.local/bin/codex"
dest="$packages/open-arqon-0.177.4"
verify() {
    local version
    version=$(timeout 30 "$1" --version) || return 1
    [[ "$version" == "codex-cli 0.177.4" ]] || return 1
    timeout 30 "$1" app-server --help >/dev/null || return 1
    echo "$version"
}
for tool in tail sha256sum dpkg-deb timeout mktemp; do
    command -v "$tool" >/dev/null || fail "Missing $tool. Check the local environment in Settings."
done
mkdir -p "$packages" "$HOME/.local/bin"
if [[ -e "$launcher" || -L "$launcher" ]]; then
    [[ -L "$launcher" && "$(readlink "$launcher")" == "$dest/launch" ]] ||
        fail "Existing $launcher left unchanged. Check your Codex path."
fi
[[ ! -e "$PREFIX/bin/codex" ]] || fail "A Termux Codex is already installed."

# Recover a verified runtime even if Android stopped us between rename and linking.
# Never replace unrelated packages, account data or the user's own launcher.
if [[ -e "$dest" || -L "$dest" ]]; then
    [[ ! -L "$dest" && -f "$dest/.arqon-managed" ]] || fail "Existing $dest left unchanged."
    if [[ -x "$dest/bin/codex-code-mode-host" && -f "$dest/lib/libssl.so.4" && -f "$dest/lib/libcrypto.so.4" ]] && verify "$dest/launch"; then
        [[ -L "$launcher" ]] || ln -s "$dest/launch" "$launcher"
        echo "Codex is ready."
        exit 0
    fi
fi
stage=$(mktemp -d "${1:-$packages}/.arqon-install.XXXXXXXX")
trap 'rm -rf -- "$stage"' EXIT
echo "Preparing Codex for Android (offline)…"
# Some dpkg-deb versions require a seekable archive and reject stdin as truncated.
archive="$stage/runtime.deb"
tail -c @BYTES@ "$0" > "$archive" || fail "Could not prepare Codex. Check free storage."
digest=$(sha256sum "$archive")
[[ ${digest%% *} == @DIGEST@ ]] || fail "Damaged Codex package. Check your copy of Open Arqon."
echo "Extracting Codex, code-mode host and OpenSSL…"
dpkg-deb -x "$archive" "$stage" || fail "Extraction failed. Check free storage."
rm -f -- "$archive"
chmod 700 "$stage/bin/codex" "$stage/bin/codex-code-mode-host" "$stage/lib/"*.so.4
cat > "$stage/launch" <<'LAUNCH'
#!/system/bin/sh
runtime="$HOME/.codex/packages/open-arqon-0.177.4"
export LD_LIBRARY_PATH="$runtime/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
exec "$runtime/bin/codex" "$@"
LAUNCH
chmod 700 "$stage/launch"
echo "Checking Codex version and app-server…"
LD_LIBRARY_PATH="$stage/lib${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}" verify "$stage/bin/codex" ||
    fail "The Android CLI could not start. No launcher was installed."
touch "$stage/.arqon-managed"
if [[ -d "$dest" ]]; then
    [[ ! -L "$dest" && -f "$dest/.arqon-managed" ]] || fail "Existing $dest left unchanged."
    rm -rf -- "$dest"
fi
mv -T "$stage" "$dest"
[[ -L "$launcher" ]] || ln -s "$dest/launch" "$launcher"
if ! verify "$launcher"; then
    rm -f -- "$launcher"
    rm -rf -- "$dest"
    fail "Launcher verification failed."
fi
echo "Codex installed and verified."
exit 0
