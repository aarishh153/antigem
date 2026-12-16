#!/usr/bin/env bash
# The only trigger is .github/open-arqon-release.json. For an already tested build
# pin the source SHA, artifact ID and digest. For a new build, change the existing
# build request in the same push and use commit "current" with no artifact/sha256.
# "check" never signs. Only an explicit "publish" request can enter the environment.
set -euo pipefail
umask 077
die() { echo "::error::$*" >&2; exit 1; }
phase=${1:?Expected check, prepare or publish}
case "$phase" in check|prepare|publish) ;; *) die "Invalid phase";; esac
repo=aarishh153/antigem
branch=refactor/strip-features-and-agents
api="repos/$repo"
request=.github/open-arqon-release.json
cert=58a6b4a92588c8cdeb0486c96a6b124b6563638e344a1e5d76d82ead99ded33b
[[ "$GITHUB_REPOSITORY" == "$repo" && "$GITHUB_REF" == "refs/heads/$branch" && "$GITHUB_EVENT_NAME" == push ]]
[[ "$(git rev-parse HEAD)" == "$GITHUB_SHA" ]]
mode=$(jq -er .mode "$request")
source_sha=$(jq -er .commit "$request")
version=$(python3 scripts/release_version.py name)
code=$(python3 scripts/release_version.py code)
channel=$(python3 scripts/release_version.py channel)
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-beta\.[0-9]+)?$ && "$code" =~ ^[1-9][0-9]*$ ]]
[[ "$mode" == check || "$mode" == publish ]] || die "Bad release mode"
[[ "$phase" == check || "$mode" == publish ]] || die "Not a publish request"
jq -e --arg version "$version" --argjson code "$code" '.version == $version and .code == $code' "$request" >/dev/null ||
  die "Version or code does not match version.json"
if [[ "$source_sha" == current ]]; then
  jq -e 'has("artifact") == false and has("sha256") == false' "$request" >/dev/null
  source_sha="$GITHUB_SHA"
else
  [[ "$source_sha" =~ ^[0-9a-f]{40}$ ]]
  jq -e '(.artifact|type == "number" and . > 0) and (.sha256|test("^[0-9a-f]{64}$"))' "$request" >/dev/null
  gh api "$api/compare/$source_sha...$GITHUB_SHA" --jq .merge_base_commit.sha | grep -Fxq "$source_sha" ||
    die "Build is not an ancestor of the release request"
fi
name="Open-Arqon-v$version-arm64.apk"
tag="v$version"
work="$RUNNER_TEMP/open-arqon"
mkdir -p "$work"
input="$work/$name.unsigned"
signed="$work/$name"
tools=$(dirname "$(find "$ANDROID_HOME/build-tools" -type f -name apksigner | sort -V | tail -1)")
[[ -x "$tools/apksigner" && -x "$tools/aapt2" && -x "$tools/zipalign" ]]
guard() {
  [[ "$(gh api "$api/git/ref/heads/$branch" --jq .object.sha)" == "$GITHUB_SHA" ]] || die "Branch moved. Recheck the release."
  gh api "$api/contents/version.json?ref=$source_sha" --jq .content | base64 -d | cmp - version.json ||
    die "Source metadata differs from active updater metadata"
  gh api "$api/git/matching-refs/tags/$tag" > "$work/tags.json"
  jq -e --arg ref "refs/tags/$tag" 'type=="array" and all(.[]; .ref != $ref)' "$work/tags.json" >/dev/null ||
    die "Tag exists. Never overwrite an existing version."
  gh api --paginate "$api/releases?per_page=100" --jq '.[].tag_name' > "$work/releases"
  if grep -Fxq "$tag" "$work/releases"; then die "Release or draft already exists"; fi
}
guard
verify_apk() {
  local file=$1
  "$tools/aapt2" dump badging "$file" > "$work/badging"
  grep -F "package: name='open.arqon' versionCode='$code' versionName='$version'" "$work/badging"
  grep -E "^native-code:.*'arm64-v8a'" "$work/badging"
  grep -F "launchable-activity: name='ai.antigem.MainActivity'" "$work/badging"
  "$tools/zipalign" -c -P 16 4 "$file"
  unzip -tq "$file"
  unzip -p "$file" META-INF/version-control-info.textproto | grep -F "revision: \"$source_sha\""
  unzip -Z1 "$file" > "$work/entries"
  for item in assets/codex-arm64.sh assets/bin/am.apk assets/bin/agy_ide_bridge.xz assets/glibc-min-arm64.tar.xz; do
    grep -Fxq "$item" "$work/entries"
  done
}
verify_signature() {
  "$tools/apksigner" verify --verbose --print-certs "$1" > "$work/certs"
  grep -Fx 'Number of signers: 1' "$work/certs"
  # SDK revisions may include the signer's SDK range in the label.
  # Require a single distinct certificate fingerprint, irrespective of that label.
  grep -F 'certificate SHA-256 digest:' "$work/certs"
  local fingerprints
  fingerprints=$(awk '/certificate SHA-256 digest: / {print tolower($NF)}' "$work/certs" | sort -u)
  [[ "$fingerprints" == "$cert" ]] || die "Unexpected signing certificate"
  grep -E '^Verified using v[23] scheme .*: true$' "$work/certs" > "$work/schemes"
  cat "$work/schemes"
  grep -q '^Verified using v2 ' "$work/schemes"
  grep -q '^Verified using v3 ' "$work/schemes"
}
# A phone-signed request refers only to public signature data. The blob is the
# base64 text of a zstd patch against this exact artifact, never a signing key.
signing=github
if jq -e 'has("signature_blob") or has("signed_sha256")' "$request" >/dev/null; then
  signing=phone
  blob=$(jq -er .signature_blob "$request")
  expected=$(jq -er .signed_sha256 "$request")
  [[ "$blob" =~ ^[0-9a-f]{40}$ && "$expected" =~ ^[0-9a-f]{64}$ ]]
  jq -e '.commit != "current"' "$request" >/dev/null
fi
restore_signed_apk() {
  gh api "$api/git/blobs/$blob" --jq .content | base64 -d > "$work/signature.b64"
  [[ "$(git hash-object "$work/signature.b64")" == "$blob" ]] || die "Signature blob mismatch"
  base64 -d "$work/signature.b64" > "$work/signature.zst"
  zstd -dq -M256M --patch-from="$input" "$work/signature.zst" -o "$signed"
  echo "$expected  $signed" | sha256sum -c -
  # Android signatures may change the signing block and ZIP directory offset,
  # but every APK entry must remain byte-for-byte identical to the CI build.
  python3 - "$input" "$signed" <<'PYTHON'
import sys
from zipfile import ZipFile

with ZipFile(sys.argv[1]) as before, ZipFile(sys.argv[2]) as after:
    if before.namelist() != after.namelist():
        raise SystemExit("Unexpected change to APK entries")
    for a, b in zip(before.infolist(), after.infolist()):
        if a.file_size != b.file_size or a.CRC != b.CRC:
            raise SystemExit("APK entry metadata differs")
        with before.open(a) as original, after.open(b) as result:
            while True:
                data = original.read(1024 * 1024)
                if data != result.read(1024 * 1024):
                    raise SystemExit("APK entry bytes differ")
                if not data:
                    break
    print(f"All {len(before.infolist())} entries match the original build.")
PYTHON
  verify_signature "$signed"
  verify_apk "$signed"
}
if [[ "$phase" != publish ]]; then
  # CI and the APK builder run independently. Only the latest run of each counts.
  for n in {1..180}; do
    gh api "$api/actions/runs?event=push&head_sha=$source_sha&per_page=100" > "$work/runs"
    state=$(jq -r --arg sha "$source_sha" --arg branch "$branch" '
      [.workflow_runs[] | select(.head_sha==$sha and .head_branch==$branch and .event=="push")
       | select(.path==".github/workflows/verify.yml" or .path==".github/workflows/open-arqon-apk.yml")]
      | group_by(.path) | map(max_by(.id))
      | if any(.[]; .status=="completed" and .conclusion!="success") then "failed"
        elif length==2 and all(.[]; .status=="completed" and .conclusion=="success")
        then (.[]|select(.path==".github/workflows/open-arqon-apk.yml")|.id) else "pending" end' "$work/runs")
    [[ "$state" != failed ]] || die "Build or tests did not pass"
    [[ "$state" == pending ]] || break
    [[ "$phase" == check && "$source_sha" == "$GITHUB_SHA" ]] || die "Successful CI and build required"
    sleep 20
  done
  [[ "$state" =~ ^[0-9]+$ ]] || die "Timed out waiting for both runs"
  gh api "$api/actions/runs/$state/artifacts" > "$work/artifacts"
  jq -e --arg sha "$source_sha" --arg branch "$branch" --arg name "$name.unsigned" --argjson run "$state" '
    [.artifacts[] | select(.expired==false and .name==$name and .workflow_run.head_branch==$branch
      and .workflow_run.head_sha==$sha and .workflow_run.id==$run and .workflow_run.repository_id==1497293239)]
    | if length==1 then .[0] else error("Expected exactly one unsigned ARM artifact") end' "$work/artifacts" > "$work/artifact"
  artifact=$(jq -er .id "$work/artifact")
  digest=$(jq -er '.digest | sub("^sha256:";"")' "$work/artifact")
  [[ "$artifact" =~ ^[0-9]+$ && "$digest" =~ ^[0-9a-f]{64}$ ]]
  jq -e --argjson artifact "$artifact" --arg hash "$digest" '
    .commit=="current" or (.artifact==$artifact and .sha256==$hash)' "$request" >/dev/null
  [[ "$phase" == check || "$digest" == "$INPUT_HASH" ]]
  gh api "$api/actions/artifacts/$artifact/zip" > "$input"
  echo "$digest  $input" | sha256sum -c -
  verify_apk "$input"
  if "$tools/apksigner" verify "$input" >/dev/null 2>&1; then die "Input must be unsigned"; fi
  if [[ "$signing" == phone ]]; then restore_signed_apk; fi
  guard
  printf 'signing=%s\n' "$signing" >> "$GITHUB_OUTPUT"
  printf 'mode=%s\ninput_hash=%s\n' "$mode" "$digest" >> "$GITHUB_OUTPUT"
  printf 'ANDROID_BUILD_TOOLS=%s\nINPUT_APK=%s\nSIGNED_APK=%s\n' "$tools" "$input" "$signed" >> "$GITHUB_ENV"
  printf 'Verified **%s** (%s), commit `%s`, artifact %s. Mode **%s**.\n' "$version" "$code" "$source_sha" "$artifact" "$mode" >> "$GITHUB_STEP_SUMMARY"
  exit 0
fi
echo "$INPUT_HASH  $input" | sha256sum -c -
verify_apk "$signed"
verify_signature "$signed"
sha=$(sha256sum "$signed" | cut -d' ' -f1)
if [[ "$signing" == phone && "$sha" != "$expected" ]]; then die "Signed APK changed"; fi
python3 scripts/release_version.py changelog > "$work/notes.md"
printf '\nSHA-256 `%s`\n' "$sha" >> "$work/notes.md"
flags=()
case "$channel" in
  beta) flags+=(--prerelease --latest=false) ;;
  stable) ;;
  *) die "Invalid release channel" ;;
esac
guard
gh release create "$tag" "$signed" --repo "$repo" --target "$source_sha" "${flags[@]}" \
  --title "Open Arqon $tag" --notes-file "$work/notes.md"
url="https://github.com/$repo/releases/download/$tag/$name"
gh api "$api/releases/tags/$tag" > "$work/release"
jq -e --arg url "$url" --arg channel "$channel" '
  .draft==false and .prerelease==($channel=="beta") and
  any(.assets[]; .browser_download_url==$url and .state=="uploaded")' "$work/release" >/dev/null
[[ "$(gh api "$api/git/ref/tags/$tag" --jq .object.sha)" == "$source_sha" ]]
curl --retry 6 --retry-all-errors -fsSIL "$url" -o /dev/null
curl --retry 6 --retry-all-errors -fsSL "$url" -o "$work/public.apk"
cmp "$signed" "$work/public.apk"
sha256sum "$work/public.apk"
verify_signature "$work/public.apk"
verify_apk "$work/public.apk"
curl --retry 5 --retry-all-errors -fsSL -H 'Cache-Control: no-cache' \
  "https://raw.githubusercontent.com/$repo/$branch/version.json" | cmp - version.json
printf '[%s](%s)\n\nPublic download verified. SHA-256 `%s`\n' "$name" "$url" "$sha" >> "$GITHUB_STEP_SUMMARY"
