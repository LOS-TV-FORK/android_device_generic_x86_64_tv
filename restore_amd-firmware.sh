#!/bin/bash
#
# Restore firmware/{amdgpu,radeon} for the x86_64 TV product.
#
# The blobs are zstd-compressed copies of the in-tree linux-firmware project
# (device/generic/firmware, manifest project device_generic_firmware). They
# are proprietary-licensed and must never reach GitHub, so they are restored
# from the synced tree instead of being downloaded: no network access needed.
#
# Run after `repo sync`, before building. Idempotent: files that already
# decompress to the source content are left untouched.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" &>/dev/null && pwd)"
ANDROID_ROOT="$(cd "${SCRIPT_DIR}/../../.." &>/dev/null && pwd)"
SRC_ROOT="${ANDROID_ROOT}/device/generic/firmware"
DEST_ROOT="${SCRIPT_DIR}/firmware"

if ! command -v zstd >/dev/null 2>&1; then
    echo "error: zstd is required (e.g. apt install zstd)" >&2
    exit 1
fi
if [ ! -d "${SRC_ROOT}/amdgpu" ] || [ ! -d "${SRC_ROOT}/radeon" ]; then
    echo "error: ${SRC_ROOT}/{amdgpu,radeon} not found - run repo sync first" >&2
    exit 1
fi

count=0
for family in amdgpu radeon; do
    mkdir -p "${DEST_ROOT}/${family}"
    for src in "${SRC_ROOT}/${family}"/*; do
        [ -f "${src}" ] || continue
        dst="${DEST_ROOT}/${family}/$(basename "${src}").zst"
        if [ -f "${dst}" ] && zstd -dcq "${dst}" 2>/dev/null | cmp -s - "${src}"; then
            continue
        fi
        zstd -qf "${src}" -o "${dst}"
        count=$((count + 1))
    done
done

echo "restore_amd-firmware: ${count} blob(s) (re)compressed into ${DEST_ROOT}"
