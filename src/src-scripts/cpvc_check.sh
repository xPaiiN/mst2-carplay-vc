#!/bin/sh
# Made by xPaiiN <3
# github.com/xPaiiN/mst2-carplay-vc
# v3.0
# "Update - Step 1 - Verify": reads the package that cpvc_update.sh would take and compares it with the unit.
# Changes nothing on the unit. A package that passes is noted in RAM; cpvc_update.sh starts only with that note.
exec 2>/dev/null
LIB="${CPVC_ROOT:-}/tsd/lib/carplayvc"
UPD="$LIB/.upd"
PASSED="${CPVC_ROOT:-}/ramdisk/carplayvc/cpvc-verified"
rm -f "$PASSED"
echo "MST2 CarPlay VC - verify script"
echo "-----------------------------------------"

quit() {
    echo ""
    echo "Error: $1"
    echo "$2"
    echo ""
    echo "${3:-Do not start the update.} Nothing was changed."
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

# The newest package of both slots, the same choice as in cpvc_update.sh.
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
_pkg="$_best/custom/cpvc-package.txt"
_new=$(value "$_pkg" release)
_was=$(value "$UPD/installed" release)
if [ -z "$_was" ] && [ -f "${CPVC_ROOT:-}/tsd/var/carplayvc/active" ]; then echo "installed:   2.0"; else echo "installed:   ${_was:-none}"; fi
echo "SD card:     $_new"

_files=0
while read _k _p _z; do
    [ "$_k" = file ] || continue
    [ "$(size "$_best/$_p")" = "$_z" ] || quit "the package on the SD card is incomplete (U02)" "$_p is missing or damaged."
    case "$_p" in *.sh) sh -n "$_best/$_p" 2>/dev/null || quit "the package on the SD card is incomplete (U02)" "$_p is damaged." ;; esac
    _files=$((_files + 1))
done < "$_pkg"
[ "$_files" -gt 0 ] || quit "the package on the SD card is incomplete (U02)" "The package list is empty."
echo "files:       $_files ok"

[ -d "$LIB" ] || quit "the patch is not installed (U03)" "Select 'Install' instead."
[ ! -f "$UPD/journal" ] || quit "the last update was interrupted (U12)" "Select 'Update - Step 2 - Execute' to undo it, or 'Uninstall'." "The unit has an open update."
[ -n "$_was" ] && [ "$(number "$_was")" -ge "$(number "$(value "$_pkg" min_from)")" ] || quit "the installed version needs a new install once (U13)" "Select 'Uninstall', reboot, then select 'Install'."
[ "$_bestnum" -ge "$(number "$_was")" ] || quit "the SD card has an older version (U05)" "Installed: v$_was, SD card: v$_new."

# The new package knows which firmware it supports.
_newlib="$_best/custom/greenmenu/scripts/cpvc_lib.sh"
grep -q '^CPVC_API=30$' "$_newlib" 2>/dev/null || quit "the package on the SD card is incomplete (U02)" "cpvc_lib.sh does not fit."
( . "$_newlib"; detect_hu && hu_tested ) || quit "this package does not support your firmware (U07)" "Your installed version keeps working."
echo "firmware:    ok"
( . "$_newlib"; ! v1_present && ! old_full_present ) || quit "another or older patch is installed (U04)" "Remove it with its own menu first."
( . "$_newlib"; [ -f "$STATE/active" ] && patch_owned ) || quit "the installed version is not complete (U14)" "Select 'Uninstall', reboot, then select 'Install'."
echo "patch:       ok"
mkdir -p "${PASSED%/*}"
cp "$_pkg" "$PASSED" && cmp "$_pkg" "$PASSED" >/dev/null 2>&1 || { rm -f "$PASSED"; quit "the result could not be noted (U15)" "Reboot the HU and verify again."; }

echo ""
if [ "$_bestnum" = "$(number "$_was")" ]; then
    echo "v$_was is already installed. No update available."
    echo "The update would only repair changed files."
else
    echo "Update available: v$_was -> v$_new"
    echo "Now select 'Update - Step 2 - Execute'."
fi
echo ""
echo "Nothing was changed."
exit 0
