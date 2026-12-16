#!/data/data/open.arqon/files/usr/bin/bash
set -euo pipefail
umask 077
fail() { echo "Codex: $*" >&2; exit 1; }
case "${PREFIX:-}" in
    /data/data/open.arqon/files/usr|/data/user/0/open.arqon/files/usr) ;;
    *) fail "Run this inside Open Arqon's local Android terminal." ;;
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
if [[ -e "$launcher" || -L "$launcher" ]]; then
    if [[ "$launcher" -ef "$dest/launch" ]] && verify "$launcher"; then
        echo "Codex is already installed."
        exit 0
    fi
    fail "Existing $launcher left unchanged. Check your Codex path."
fi
[[ ! -e "$PREFIX/bin/codex" ]] || fail "A Termux Codex is already installed."
for tool in tail sha256sum dpkg-deb timeout mktemp; do
    command -v "$tool" >/dev/null || fail "Missing $tool in the local terminal."
done
mkdir -p "$packages" "$HOME/.local/bin"
stage=$(mktemp -d "$packages/.arqon-install.XXXXXXXX")
trap 'rm -rf -- "$stage"' EXIT
echo "Preparing Codex for Android (offline)…"
digest=$(tail -c @BYTES@ "$0" | sha256sum)
[[ ${digest%% *} == @DIGEST@ ]] || fail "Damaged download. Download the installer again."
echo "Extracting Codex, code-mode host and OpenSSL…"
tail -c @BYTES@ "$0" | dpkg-deb -x - "$stage" || fail "Extraction failed. Check free storage."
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
[[ ! -e "$dest" && ! -L "$dest" ]] || fail "Existing $dest left unchanged."
mv -T "$stage" "$dest"
ln -s "$dest/launch" "$launcher" || { rm -rf -- "$dest"; fail "Cannot activate Codex."; }
if ! verify "$launcher"; then
    rm -f -- "$launcher"
    rm -rf -- "$dest"
    fail "Launcher verification failed."
fi
echo "Codex installed and verified. Refresh Codex in Open Arqon."
exit 0
