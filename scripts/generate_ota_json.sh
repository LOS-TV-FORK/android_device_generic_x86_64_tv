#!/bin/bash
# Generate the builds.json consumed by the Updater app
# (org.lineageos.updater) against our GitHub OTA repository
# (https://github.com/LOS-TV-FORK/x86_64_tv-ota).
#
# Usage:
#   generate_ota_json.sh <ota-zip> <release-tag> [device] [version]
#
#   <ota-zip>      AB OTA package built with 'm otapackage', e.g.
#                  out/target/product/x86_64_tablet/lineage_x86_64_tv-ota.zip
#   <release-tag>  GitHub release tag the zip will be published under
#                  (e.g. v20261020). The zip must be uploaded as a release
#                  asset with its original filename.
#   [device]       target device (default x86_64_tablet). Output goes to
#                  ./<device>/builds.json (repo-main directory layout).
#   [version]      LineageOS version. Defaults to parsing it from a
#                  dated filename like lineage-23.2-20261020-UNOFFICIAL-x86_64_tv.zip.
#
# The Updater app parses the response with kotlinx.serialization as a
# plain JSON array of NetworkUpdate objects (UpdatesNetworkDataSource
# .fetchUpdates -> Json.decodeFromString<List<NetworkUpdate>>), with
# these fields required:
#   - datetime (long), type, version (strings)
#   - files[0]: filename, url, sha256 (== downloadId), size
#   - os_sdk_level (int): MUST match or exceed the device's SDK, otherwise
#     the update is silently treated as a downgrade and hidden
#     (UpdateUtils.sanitiseOsSdkLevel / osSdkLevel comparison).
#   - ota_property_files: offsets of payload.bin/payload_metadata.bin/
#     payload_properties.txt inside the zip. The A/B OTA build system
#     already writes exactly this string into META-INF/com/android/
#     metadata as 'ota-property-files=...', so we copy it verbatim.
#
# Output must be pushed to the repo as <device>/builds.json, and the zip
# to a GitHub release with 'gh release create <tag> <zip>'.
set -euo pipefail

if [ $# -lt 2 ]; then
	echo "Usage: $0 <ota-zip> <release-tag> [device]" >&2
	exit 1
fi

ZIP_PATH=$1
TAG=$2
DEVICE=${3:-x86_64_tablet}
VERSION=${4:-}

GITHUB_REPO=LOS-TV-FORK/x86_64_tv-ota

if [ ! -f "$ZIP_PATH" ]; then
	echo "OTA zip not found: $ZIP_PATH" >&2
	exit 1
fi

ZIP_NAME=$(basename "$ZIP_PATH")

# Read META-INF/com/android/metadata as key=value lines.
META=$(unzip -p "$ZIP_PATH" META-INF/com/android/metadata)

post_device=$(sed -n 's/^pre-device=//p' <<< "$META")
if [ "$post_device" != "$DEVICE" ]; then
	echo "Zip targets device '$post_device', expected '$DEVICE'" >&2
	exit 1
fi

datetime=$(sed -n 's/^post-timestamp=//p' <<< "$META")
os_sdk_level=$(sed -n 's/^post-sdk-level=//p' <<< "$META")
os_patch_level=$(sed -n 's/^post-security-patch-level=//p' <<< "$META")
ota_property_files=$(sed -n 's/^ota-property-files=//p' <<< "$META")

if [ -z "$datetime" ] || [ -z "$os_sdk_level" ] || [ -z "$ota_property_files" ]; then
	echo "Incomplete OTA metadata (missing post-timestamp/post-sdk-level/ota-property-files)" >&2
	exit 1
fi

# lineage-23.2-YYYYMMDD-UNOFFICIAL-<device>.zip -> version=23.2
if [ -z "$VERSION" ]; then
	VERSION=$(sed -n 's/^lineage-\([0-9][0-9.]*\)-.*/\1/p' <<< "$ZIP_NAME")
	if [ -z "$VERSION" ]; then
		echo "Could not extract version from filename '$ZIP_NAME'; pass it as the 4th argument" >&2
		exit 1
	fi
fi

if [ "$os_sdk_level" -lt 36 ]; then
	echo "WARNING: os_sdk_level=$os_sdk_level < 36, devices on Android 16 will" \
		"NOT see this as an update" >&2
fi

size=$(stat -c %s "$ZIP_PATH")
sha256=$(sha256sum "$ZIP_PATH" | cut -d' ' -f1)
URL="https://github.com/${GITHUB_REPO}/releases/download/${TAG}/${ZIP_NAME}"

OUT_DIR=${DEVICE}
OUT_FILE=${OUT_DIR}/builds.json
mkdir -p "$OUT_DIR"

cat > "$OUT_FILE" <<JSON
[
    {
        "datetime": ${datetime},
        "type": "unofficial",
        "version": "${VERSION}",
        "files": [
            {
                "filename": "${ZIP_NAME}",
                "url": "${URL}",
                "sha256": "${sha256}",
                "size": ${size},
                "os_patch_level": "${os_patch_level}",
                "os_sdk_level": ${os_sdk_level},
                "ota_property_files": "${ota_property_files}"
            }
        ]
    }
]
JSON

echo "Wrote $OUT_FILE"
echo "Next steps (perform together):"
echo "  gh release create $TAG '$ZIP_PATH'"
echo "  git add $OUT_FILE && git commit && git push  (repo: $GITHUB_REPO, branch main)"
echo "Verify:"
echo "  curl -sI '$URL' | head -1   -> 302 (release asset redirect to objects.githubusercontent.com)"
