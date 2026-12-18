#!/data/data/com.termux/files/usr/bin/bash
set -Eeuo pipefail

GAME_ROOT_INPUT="${1:-}"
EXE_REL="${2:-}"
FPS_LIMIT="${3:-60}"
PREFIX="${PREFIX:-/data/data/com.termux/files/usr}"
TMPDIR="${TMPDIR:-$PREFIX/tmp}"
export TMPDIR
WINE="$PREFIX/opt/hangover-wine/bin/wine"
DXVK_DIR="$HOME/.local/share/pes2017-runtime/dxvk-3.1.1"
WINEPREFIX="$HOME/.local/share/pes2017-wine"

say() { printf '\n[PES2017] %s\n' "$*"; }
fail() { printf '\n[ERROR] %s\n' "$*" >&2; exit 1; }

[ -n "$GAME_ROOT_INPUT" ] || fail "Folder game tidak diberikan."
[ -n "$EXE_REL" ] || fail "Path PES2017.exe tidak diberikan."
case "$FPS_LIMIT" in 30|45|60|90) ;; *) fail "FPS limit harus 30, 45, 60, atau 90." ;; esac
case "$EXE_REL" in
    /*|..|../*|*/../*|*/..) fail "Path executable relatif tidak aman." ;;
esac

command -v realpath >/dev/null 2>&1 || fail "realpath tidak tersedia."
GAME_ROOT="$(realpath -e -- "$GAME_ROOT_INPUT")"
EXE_PATH="$(realpath -e -- "$GAME_ROOT/$EXE_REL")"
case "$EXE_PATH" in "$GAME_ROOT"/*) ;; *) fail "Executable berada di luar folder game yang dipilih." ;; esac
[ -f "$EXE_PATH" ] || fail "PES2017.exe tidak ditemukan."
[ -r "$EXE_PATH" ] || fail "Termux tidak bisa membaca PES2017.exe. Aktifkan izin penyimpanan Termux."

[ -x "$WINE" ] || fail "Hangover-Wine belum terpasang. Tekan INSTALL RUNTIME di launcher."
[ -f "$PREFIX/opt/hangover-wine/lib/wine/aarch64-windows/libwow64fex.dll" ] || fail "Backend FEX belum terpasang."
[ -s "$DXVK_DIR/d3d9-x32.dll" ] || fail "DXVK x32 belum terpasang. Jalankan INSTALL RUNTIME."
[ -s "$DXVK_DIR/d3d9-aarch64.dll" ] || fail "DXVK AArch64 belum terpasang. Jalankan INSTALL RUNTIME."
[ -s "$DXVK_DIR/dxvk.sha256" ] || fail "Checksum DLL DXVK tidak ditemukan. Jalankan ulang INSTALL RUNTIME."
(cd "$DXVK_DIR" && sha256sum -c dxvk.sha256) || fail "Verifikasi DLL DXVK gagal. Jalankan ulang INSTALL RUNTIME."
command -v termux-x11 >/dev/null 2>&1 || fail "Paket termux-x11-nightly belum terpasang."

for CPK_NAME in dt00_win.cpk dt10_win.cpk; do
    CPK_PATH="$(find "$GAME_ROOT" -maxdepth 3 -type f -iname "$CPK_NAME" -print -quit)"
    [ -n "$CPK_PATH" ] || fail "$CPK_NAME tidak ditemukan di folder game."
    [ "$(head -c 4 "$CPK_PATH")" = "CPK " ] || fail "Signature $CPK_NAME tidak valid."
done

say "Memeriksa driver Vulkan..."
if ! command -v vulkaninfo >/dev/null 2>&1; then
    fail "vulkaninfo tidak tersedia. Pasang vulkan-tools dan driver Turnip."
fi
VULKAN_SUMMARY="$(vulkaninfo --summary 2>&1)" || fail "vulkaninfo gagal membaca driver. Periksa instalasi Turnip/Vulkan."
if ! printf '%s\n' "$VULKAN_SUMMARY" | grep -Eq 'apiVersion[[:space:]]*=[[:space:]]*1\.([3-9]|[1-9][0-9])'; then
    fail "Driver tidak melaporkan Vulkan 1.3. DXVK 3.x tidak dapat dijalankan dengan aman."
fi

export DISPLAY=:1
export PULSE_SERVER=127.0.0.1
termux-x11 :1 -ac >/dev/null 2>&1 &
for attempt in $(seq 1 30); do
    if [ -S "$TMPDIR/.X11-unix/X1" ]; then break; fi
    sleep 0.5
done
[ -S "$TMPDIR/.X11-unix/X1" ] || fail "X11 belum siap. Buka aplikasi Termux:X11 dan coba lagi."

pulseaudio --start --exit-idle-time=-1 >/dev/null 2>&1 || true

export WINEPREFIX
export WINEARCH=win64
export HODLL=libwow64fex.dll
export WINEDLLOVERRIDES="d3d9=n,b"
export PATH="$PREFIX/opt/hangover-wine/bin:$PREFIX/bin:$PATH"

mkdir -p "$WINEPREFIX/drive_c/windows/system32" "$WINEPREFIX/drive_c/windows/syswow64"
if [ ! -f "$WINEPREFIX/system.reg" ]; then
    say "Membuat Wine prefix WoW64 pertama kali..."
    WINEBOOT="$PREFIX/opt/hangover-wine/bin/wineboot"
    if [ -x "$WINEBOOT" ]; then
        "$WINEBOOT" -u
    else
        "$WINE" wineboot -u
    fi
fi

install -m 0644 "$DXVK_DIR/d3d9-x32.dll" "$WINEPREFIX/drive_c/windows/syswow64/d3d9.dll"
install -m 0644 "$DXVK_DIR/d3d9-aarch64.dll" "$WINEPREFIX/drive_c/windows/system32/d3d9.dll"

EXE_DIR="$(dirname "$EXE_PATH")"
mkdir -p "$DXVK_DIR/logs" "$DXVK_DIR/state-cache"
printf 'd3d9.maxFrameRate = %s\n' "$FPS_LIMIT" > "$DXVK_DIR/dxvk.conf"
export DXVK_CONFIG_FILE="$DXVK_DIR/dxvk.conf"
export DXVK_LOG_PATH="$DXVK_DIR/logs"
export DXVK_STATE_CACHE_PATH="$DXVK_DIR/state-cache"

say "Menjalankan melalui Hangover-Wine + FEX x86-32 + DXVK D3D9."
say "Executable: $EXE_PATH"
say "Working directory: $EXE_DIR"
say "FPS cap DXVK: $FPS_LIMIT"
say "Jika layar X11 belum tampak, pindah ke aplikasi Termux:X11 dari recent apps."

cd "$EXE_DIR"
exec "$WINE" "$EXE_PATH"
