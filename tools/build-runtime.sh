#!/usr/bin/env bash
#
# Assembles the runtime payload that ships inside the APK:
#
#   app/src/main/assets/runtime/rootfs.zip          Ubuntu 24.04 arm64 + Node 24
#   app/src/main/assets/runtime/rootfs-symlinks.tsv symlink manifest (ZIP has no links)
#   app/src/main/assets/runtime/version.txt         payload identity
#   app/src/main/assets/runtime/bin/proot           Termux PRoot (Android arm64)
#   app/src/main/assets/runtime/bin/proot-loader    PRoot exec loader
#   app/src/main/assets/runtime/bin/asar-extract.mjs
#   app/src/main/assets/runtime/lib/*.so            PRoot host dependencies
#
# Everything is pinned and hash-verified. The official DeepAI Code AppImage is
# NOT part of the payload; the app downloads it from DeepAI at first run.
#
# Usage: bash tools/build-runtime.sh
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

CACHE="$ROOT/.cache/runtime"
BUILD="$ROOT/.cache/build"
ASSETS="$ROOT/app/src/main/assets/runtime"

UBUNTU_VERSION="24.04.4"
UBUNTU_FILE="ubuntu-base-${UBUNTU_VERSION}-base-arm64.tar.gz"
UBUNTU_URL="https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/${UBUNTU_FILE}"
UBUNTU_SHA256="04207713ece899c3740823d33690441ad3a7f0ded1101aca744e2b0f37ac7ff2"

NODE_VERSION="24.24.0"
NODE_FILE="node-v${NODE_VERSION}-linux-arm64.tar.xz"
NODE_URL="https://nodejs.org/dist/v${NODE_VERSION}/${NODE_FILE}"
NODE_SHA256="1d72b6c0f94bed300f455af7a57c373b1b899cf6768c51176b336a200db5de31"

PROOT_VERSION="5.1.107.105"
PROOT_FILE="proot_${PROOT_VERSION}_aarch64.deb"
PROOT_URL="https://packages.termux.dev/apt/termux-main/pool/main/p/proot/${PROOT_FILE}"
PROOT_SHA256="da329490a50b9708d3be17357013cb3cd1c20b84c1849b51d437cb19ea2b1439"

TALLOC_VERSION="2.5.0"
TALLOC_FILE="libtalloc_${TALLOC_VERSION}_aarch64.deb"
TALLOC_URL="https://packages.termux.dev/apt/termux-main/pool/main/libt/libtalloc/${TALLOC_FILE}"
TALLOC_SHA256="556591f43bb773ad8777e1a29522640866a55f95dab71914418b94a8c58ad5a7"

SHMEM_VERSION="0.7"
SHMEM_FILE="libandroid-shmem_${SHMEM_VERSION}_aarch64.deb"
SHMEM_URL="https://packages.termux.dev/apt/termux-main/pool/main/liba/libandroid-shmem/${SHMEM_FILE}"
SHMEM_SHA256="0da3a24d558b93c92bcf8d611e0826a99ff96e396b148e6cdf33b47c47c57ff6"

for tool in curl tar xz ar python3 sha256sum find sort du; do
    if ! command -v "$tool" >/dev/null 2>&1; then
        echo "missing required tool: $tool" >&2
        exit 1
    fi
done

fetch() {
    local url="$1" sha="$2" dest="$3"
    if [ -f "$dest" ] && printf '%s  %s\n' "$sha" "$dest" | sha256sum -c --status; then
        echo "cached $(basename "$dest")"
        return
    fi
    mkdir -p "$(dirname "$dest")"
    echo "downloading $(basename "$dest")"
    curl -fL --retry 3 --retry-delay 2 --connect-timeout 20 -o "$dest.part" "$url"
    printf '%s  %s\n' "$sha" "$dest.part" | sha256sum -c -
    mv "$dest.part" "$dest"
}

extract_deb() {
    local deb="$1" out="$2"
    rm -rf "$out"
    mkdir -p "$out"
    (
        cd "$out"
        ar x "$deb"
        tar -xJf data.tar.xz
        rm -f data.tar.xz control.tar.xz debian-binary
    )
}

echo "== downloading pinned inputs"
fetch "$UBUNTU_URL" "$UBUNTU_SHA256" "$CACHE/$UBUNTU_FILE"
fetch "$NODE_URL" "$NODE_SHA256" "$CACHE/$NODE_FILE"
fetch "$PROOT_URL" "$PROOT_SHA256" "$CACHE/$PROOT_FILE"
fetch "$TALLOC_URL" "$TALLOC_SHA256" "$CACHE/$TALLOC_FILE"
fetch "$SHMEM_URL" "$SHMEM_SHA256" "$CACHE/$SHMEM_FILE"

echo "== extracting PRoot"
extract_deb "$CACHE/$PROOT_FILE" "$BUILD/proot"
extract_deb "$CACHE/$TALLOC_FILE" "$BUILD/talloc"
extract_deb "$CACHE/$SHMEM_FILE" "$BUILD/shmem"
TERMUX_PREFIX="data/data/com.termux/files/usr"

echo "== assembling Ubuntu $UBUNTU_VERSION rootfs"
ROOTFS="$BUILD/rootfs"
rm -rf "$ROOTFS"
mkdir -p "$ROOTFS"
tar -xzf "$CACHE/$UBUNTU_FILE" -C "$ROOTFS"

echo "== installing Node.js $NODE_VERSION"
mkdir -p "$ROOTFS/opt/node"
tar -xJf "$CACHE/$NODE_FILE" -C "$ROOTFS/opt/node" --strip-components=1
rm -rf "$ROOTFS/opt/node/include/node" "$ROOTFS/opt/node/share/doc" "$ROOTFS/opt/node/share/man"
rm -rf "$ROOTFS/opt/node/lib/node_modules/npm/docs"
ln -sfn /opt/node/bin/node "$ROOTFS/usr/local/bin/node"
ln -sfn /opt/node/bin/npm "$ROOTFS/usr/local/bin/npm"
ln -sfn /opt/node/bin/npx "$ROOTFS/usr/local/bin/npx"

echo "== configuring guest"
mkdir -p "$ROOTFS/root" "$ROOTFS/tmp" "$ROOTFS/var/tmp" \
         "$ROOTFS/etc/profile.d" "$ROOTFS/usr/local/bin" "$ROOTFS/opt" \
         "$ROOTFS/workspace"
printf 'nameserver 8.8.8.8\nnameserver 1.1.1.1\noptions timeout:2 attempts:2\n' \
    > "$ROOTFS/etc/resolv.conf"
printf '127.0.0.1 localhost\n::1 localhost\n' > "$ROOTFS/etc/hosts"
printf 'localhost\n' > "$ROOTFS/etc/hostname"
cat > "$ROOTFS/etc/profile.d/00-deepai-node.sh" <<'SH'
export PATH="/opt/node/bin:/usr/local/bin:/usr/bin:/bin:/usr/sbin:/sbin:$PATH"
SH
chmod 1777 "$ROOTFS/tmp" "$ROOTFS/var/tmp"
chmod 700 "$ROOTFS/root"
if [ -d "$ROOTFS/etc/skel" ]; then
    cp -a "$ROOTFS/etc/skel/." "$ROOTFS/root/" 2>/dev/null || true
fi

echo "== trimming"
rm -rf "$ROOTFS/usr/share/doc"/* "$ROOTFS/usr/share/man"/* "$ROOTFS/usr/share/info"/*
rm -rf "$ROOTFS/var/cache/apt"/* "$ROOTFS/var/lib/apt/lists"/*
rm -rf "$ROOTFS/tmp"/* "$ROOTFS/var/tmp"/*
mkdir -p "$ROOTFS/var/lib/apt/lists/partial"

echo "== recording symlinks"
rm -rf "$ASSETS"
mkdir -p "$ASSETS/bin" "$ASSETS/lib"
find "$ROOTFS" -type l -printf '%P\t%l\n' | LC_ALL=C sort > "$ASSETS/rootfs-symlinks.tsv"
echo "   $(wc -l < "$ASSETS/rootfs-symlinks.tsv") symlinks"

echo "== compressing rootfs"
python3 - "$ROOTFS" "$ASSETS/rootfs.zip" <<'PY'
import os
import sys
import time
import zipfile

src, out = sys.argv[1], sys.argv[2]
start = time.time()
files = 0
with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED, compresslevel=6, allowZip64=True) as archive:
    for root, dirs, names in os.walk(src):
        dirs[:] = sorted(d for d in dirs if not os.path.islink(os.path.join(root, d)))
        rel_root = os.path.relpath(root, src)
        if rel_root != ".":
            archive.writestr(rel_root.replace(os.sep, "/") + "/", b"")
        for name in sorted(names):
            full = os.path.join(root, name)
            if os.path.islink(full):
                continue
            rel = os.path.relpath(full, src).replace(os.sep, "/")
            archive.write(full, rel)
            files += 1
print(f"   {files} files, {os.path.getsize(out) / 1048576:.1f} MiB, {time.time() - start:.0f}s")
PY

echo "== installing host binaries"
cp "$BUILD/proot/$TERMUX_PREFIX/bin/proot" "$ASSETS/bin/proot"
cp "$BUILD/proot/$TERMUX_PREFIX/libexec/proot/loader" "$ASSETS/bin/proot-loader"
cp "$BUILD/talloc/$TERMUX_PREFIX/lib/libtalloc.so.2.5.0" "$ASSETS/lib/libtalloc.so.2"
cp "$BUILD/shmem/$TERMUX_PREFIX/lib/libandroid-shmem.so" "$ASSETS/lib/libandroid-shmem.so"
cp "$ROOT/tools/asar-extract.mjs" "$ASSETS/bin/asar-extract.mjs"
chmod 755 "$ASSETS/bin/proot" "$ASSETS/bin/proot-loader" "$ASSETS/lib"/*.so

VERSION="ubuntu-${UBUNTU_VERSION};node-${NODE_VERSION};proot-${PROOT_VERSION};asar-1"
printf '%s' "$VERSION" > "$ASSETS/version.txt"

echo "== done: $VERSION"
du -sh "$ASSETS" "$ASSETS/rootfs.zip"
rm -rf "$ROOTFS"
