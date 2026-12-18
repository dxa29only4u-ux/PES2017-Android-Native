#!/data/data/com.termux/files/usr/bin/bash
set -Eeuo pipefail

PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
DXVK_VERSION="3.1.1"
RUNTIME_DIR="$HOME/.local/share/pes2017-runtime/dxvk-$DXVK_VERSION"
DXVK_X32_URL="https://github.com/doitsujin/dxvk/releases/download/v$DXVK_VERSION/dxvk-$DXVK_VERSION.tar.gz"
DXVK_X32_SHA256="40565b4a724aadc4433fa4e010b4b23916d9b1f1baeee64e17186db94f54e608"
DXVK_ARM64_URL="https://mirror.msys2.org/mingw/clangarm64/mingw-w64-clang-aarch64-dxvk-3.1.1-1-any.pkg.tar.zst"
DXVK_ARM64_SHA256="58c65dddb1e218dd78b14873e398c7fdca9548f231cbf3ab9cfa27058b222c7e"

say() { printf '\n[PES2017 Runtime] %s\n' "$*"; }
fail() { printf '\n[ERROR] %s\n' "$*" >&2; exit 1; }

[ -x "$PREFIX/bin/pkg" ] || fail "Perintah pkg tidak ditemukan. Jalankan script ini dari Termux resmi."
command -v curl >/dev/null 2>&1 || fail "curl tidak tersedia."
command -v sha256sum >/dev/null 2>&1 || fail "sha256sum tidak tersedia."

say "Mengaktifkan repository grafis Termux..."
pkg update -y
pkg install -y x11-repo
pkg update -y

say "Memasang Hangover-Wine, backend FEX x86-32, Termux:X11, dan Vulkan Turnip..."
pkg install -y \
    hangover-wine \
    hangover-libwow64fex \
    hangover-libarm64ecfex \
    hangover-wowbox64 \
    termux-x11-nightly \
    mesa-vulkan-icd-freedreno \
    vulkan-tools \
    pulseaudio \
    curl \
    zstd \
    coreutils \
    findutils

WINE="$PREFIX/opt/hangover-wine/bin/wine"
WINEBOOT="$PREFIX/opt/hangover-wine/bin/wineboot"
EMULATOR_DIR="$PREFIX/opt/hangover-wine/lib/wine/aarch64-windows"
FEX_DLL="$EMULATOR_DIR/libwow64fex.dll"
ARM64EC_DLL="$EMULATOR_DIR/libarm64ecfex.dll"
BOX64_DLL="$EMULATOR_DIR/wowbox64.dll"
[ -x "$WINE" ] || fail "Hangover-Wine tidak ditemukan di $WINE. Cek hasil pkg install."
[ -x "$WINEBOOT" ] || fail "wineboot Hangover tidak ditemukan di $WINEBOOT."
[ -f "$FEX_DLL" ] || fail "Backend FEX i386 tidak ditemukan: $FEX_DLL"
[ -f "$ARM64EC_DLL" ] || fail "Backend ARM64EC FEX tidak ditemukan: $ARM64EC_DLL"
[ -f "$BOX64_DLL" ] || fail "Backend Box64 WoW64 tidak ditemukan: $BOX64_DLL"
HODLL=libwow64fex.dll "$WINE" --version

say "Meminta izin akses shared storage Termux..."
if command -v termux-setup-storage >/dev/null 2>&1; then
    termux-setup-storage || say "Izin storage belum diberikan. Jalankan termux-setup-storage lagi setelah installer."
fi

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/arm64" "$RUNTIME_DIR"

say "Mengunduh DXVK $DXVK_VERSION x32..."
curl --fail --location --retry 3 --retry-delay 2 "$DXVK_X32_URL" --output "$TMP/dxvk-x32.tar.gz"
printf '%s  %s\n' "$DXVK_X32_SHA256" "$TMP/dxvk-x32.tar.gz" | sha256sum -c -

say "Mengunduh DXVK $DXVK_VERSION AArch64..."
curl --fail --location --retry 3 --retry-delay 2 "$DXVK_ARM64_URL" --output "$TMP/dxvk-arm64.pkg.tar.zst"
printf '%s  %s\n' "$DXVK_ARM64_SHA256" "$TMP/dxvk-arm64.pkg.tar.zst" | sha256sum -c -

tar --no-same-owner --no-same-permissions -xzf "$TMP/dxvk-x32.tar.gz" -C "$TMP"
zstd -dc "$TMP/dxvk-arm64.pkg.tar.zst" | tar --no-same-owner --no-same-permissions -xf - -C "$TMP/arm64" clangarm64/bin/d3d9.dll

X32_DLL="$TMP/dxvk-$DXVK_VERSION/x32/d3d9.dll"
ARM64_DLL="$TMP/arm64/clangarm64/bin/d3d9.dll"
[ -s "$X32_DLL" ] || fail "DLL x32 DXVK tidak ditemukan di arsip."
[ -s "$ARM64_DLL" ] || fail "DLL AArch64 DXVK tidak ditemukan di paket MSYS2."

pe_machine() {
    local file="$1"
    local pe_offset machine
    [ "$(head -c 2 "$file")" = "MZ" ] || return 1
    pe_offset="$(od -An -tu4 -j 60 -N 4 "$file" | tr -d '[:space:]')"
    [[ "$pe_offset" =~ ^[0-9]+$ ]] || return 1
    machine="$(od -An -tx2 -j "$((pe_offset + 4))" -N 2 "$file" | tr -d '[:space:]')"
    printf '%s' "$machine"
}

X32_MACHINE="$(pe_machine "$X32_DLL")" || fail "Header PE DXVK x32 tidak valid."
ARM64_MACHINE="$(pe_machine "$ARM64_DLL")" || fail "Header PE DXVK AArch64 tidak valid."
[ "$X32_MACHINE" = "014c" ] || fail "DXVK x32 memiliki PE machine 0x$X32_MACHINE, seharusnya 0x014c."
[ "$ARM64_MACHINE" = "aa64" ] || fail "DXVK ARM64 memiliki PE machine 0x$ARM64_MACHINE, seharusnya 0xaa64."

install -m 0644 "$X32_DLL" "$RUNTIME_DIR/d3d9-x32.dll"
install -m 0644 "$ARM64_DLL" "$RUNTIME_DIR/d3d9-aarch64.dll"
(
    cd "$RUNTIME_DIR"
    sha256sum d3d9-x32.dll d3d9-aarch64.dll > dxvk.sha256
)
printf 'Hangover-Wine=11.16\nFEX=libwow64fex.dll\nDXVK=%s\n' "$DXVK_VERSION" > "$RUNTIME_DIR/runtime-info.txt"

say "Memeriksa Vulkan..."
command -v vulkaninfo >/dev/null 2>&1 || fail "vulkaninfo tidak tersedia setelah instalasi. Runtime tidak dinyatakan siap."
vulkaninfo --summary > "$TMP/vulkan-summary.txt" 2>&1 || fail "vulkaninfo gagal memuat driver Vulkan. Periksa Turnip dan izin perangkat."
sed -n '1,45p' "$TMP/vulkan-summary.txt"
grep -Eq 'apiVersion[[:space:]]*=[[:space:]]*1\.([3-9]|[1-9][0-9])' "$TMP/vulkan-summary.txt" || fail "Driver tidak melaporkan Vulkan 1.3+. DXVK 3.1.1 tidak dapat digunakan dengan aman."

say "Pemeriksaan prasyarat runtime selesai."
printf 'Hangover: %s\n' "$WINE"
printf 'FEX x86-32: %s\n' "$FEX_DLL"
printf 'DXVK x32 DLL: %s\n' "$RUNTIME_DIR/d3d9-x32.dll"
printf 'DXVK AArch64 DLL: %s\n' "$RUNTIME_DIR/d3d9-aarch64.dll"
HODLL=libwow64fex.dll "$WINE" --version
printf '\nPastikan Termux:X11 APK sudah terpasang, Termux diberi akses penyimpanan, dan allow-external-apps=true sudah diatur sendiri di ~/.termux/termux.properties.\n'
printf 'Jika akses penyimpanan belum aktif, jalankan: termux-setup-storage\n'
