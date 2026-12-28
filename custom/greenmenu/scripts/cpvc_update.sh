#!/bin/sh
# Made by xPaiiN <3
# github.com/xPaiiN/mst2-carplay-vc
# v3.0
# "Update - Step 2 - Execute". It only finds the package and starts the update script that comes with it, so it
# stays the same in later releases. It does not use cpvc_lib.sh: it has to work with mixed menu files too.
exec 2>/dev/null
LIB="${CPVC_ROOT:-}/tsd/lib/carplayvc"
UPD="$LIB/.upd"
PASSED="${CPVC_ROOT:-}/ramdisk/carplayvc/cpvc-verified"
echo "MST2 CarPlay VC - update script"
echo "-----------------------------------------"

# The partitions are open for writing only while files change.
close() {
    [ -n "${CPVC_ROOT:-}" ] && return 0
    mount -o ro,remount /tsd >/dev/null 2>&1
    mount -o ro,remount / >/dev/null 2>&1
    return 0
}

quit() {
    close
    echo ""
    echo "Error: $1"
    echo "$2"
    echo ""
    echo "No changes were made."
    exit 1
}

size() {
    [ -f "$1" ] || { echo 0; return; }
    ls -l "$1" 2>/dev/null | awk 'NR==1 {print $5}' 2>/dev/null
}

value() {
    awk -v k="$2" '$1==k {print $2; exit}' "$1" 2>/dev/null
}

number() {
    case "$1" in ''|.*|*.|*..*|*[!0-9.]*) echo 0; return ;; esac
    _a=${1%%.*}; _r=${1#*.}; [ "$_r" = "$1" ] && _r=0
    _b=${_r%%.*}; _c=${_r#*.}; [ "$_c" = "$_r" ] && _c=0
    _c=${_c%%.*}
    echo $((_a * 10000 + _b * 100 + _c))
}

_undone=no
if [ -f "$UPD/journal" ]; then
    _undone=yes
    if [ -f "$UPD/run/cpvc_apply.sh" ] && [ -f "$UPD/run/cpvc_lib.sh" ]; then sh "$UPD/run/cpvc_apply.sh" --undo; fi
    if [ -f "$UPD/journal" ]; then
        close
        echo ""
        echo "Error: undo incomplete (U12)"
        echo "The unit has files of two versions."
        echo ""
        echo "Do not reboot the HU yet."
        echo "Select 'Uninstall', then reboot and install again."
        exit 1
    fi
fi

_best= _bestnum=0 _card=no
for _root in "${CPVC_SD_ROOT:-}" "${CPVC_ROOT:-}/media/mp001" "${CPVC_ROOT:-}/media/mp000"; do
    [ -n "$_root" ] && [ -d "$_root/custom" ] || continue
    _card=yes
    _pkg="$_root/custom/cpvc-package.txt"
    grep -q '^end 1$' "$_pkg" 2>/dev/null && [ "$(value "$_pkg" format)" = 1 ] || continue
    _num=$(number "$(value "$_pkg" release)")
    if [ "$_num" -gt "$_bestnum" ]; then _best="$_root" _bestnum=$_num; fi
done
[ "$_card" = yes ] || quit "no SD card found (U01)" "Insert the SD card with the new package and try again."
[ -n "$_best" ] || quit "the package on the SD card is incomplete (U02)" "custom/cpvc-package.txt is missing."
[ -d "$LIB" ] || quit "the patch is not installed (U03)" "Select 'Install' instead."
# Only the package that was verified, and only once. An interrupted update goes on without it.
if [ "$_undone" = no ]; then
    cmp "$_best/custom/cpvc-package.txt" "$PASSED" >/dev/null 2>&1 || quit "this SD card is not verified yet (U15)" "Select 'Update - Step 1 - Verify' first."
fi
rm -f "$PASSED"

[ -n "${CPVC_ROOT:-}" ] || mount -o rw,remount /tsd >/dev/null 2>&1
rm -rf "$UPD/run"
_bad=
mkdir -p "$UPD/run" || _bad=cpvc_apply.sh
for _f in cpvc_apply.sh cpvc_lib.sh; do
    _src="$_best/custom/greenmenu/scripts/$_f"
    _want=$(awk -v p="custom/greenmenu/scripts/$_f" '$1=="file" && $2==p {print $3; exit}' "$_best/custom/cpvc-package.txt" 2>/dev/null)
    [ -n "$_want" ] && [ "$(size "$_src")" = "$_want" ] && cp "$_src" "$UPD/run/$_f" && cmp "$_src" "$UPD/run/$_f" >/dev/null 2>&1 &&
        sh -n "$UPD/run/$_f" 2>/dev/null || { _bad=$_f; break; }
done
if [ -n "$_bad" ]; then
    rm -rf "$UPD/run"
    [ -f "$UPD/installed" ] || rm -rf "$UPD"
    quit "the package on the SD card is incomplete (U02)" "$_bad could not be read."
fi
CPVC_SD_ROOT="$_best"
export CPVC_SD_ROOT
exec sh "$UPD/run/cpvc_apply.sh"
