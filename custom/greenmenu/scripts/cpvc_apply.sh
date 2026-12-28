#!/bin/sh
# Made by xPaiiN <3
# github.com/xPaiiN/mst2-carplay-vc
# v3.0
# The update itself, started by cpvc_update.sh from a copy on the unit. Everything is prepared next to its place, the
# old version is saved, then the files change places. Every state in between still boots.
case "$0" in */*) CPVC_SCRIPT_DIR="${0%/*}" ;; *) CPVC_SCRIPT_DIR=. ;; esac
exec 2>/dev/null
grep -q '^CPVC_API=30$' "$CPVC_SCRIPT_DIR/cpvc_lib.sh" 2>/dev/null && . "$CPVC_SCRIPT_DIR/cpvc_lib.sh" || { echo "Error: the update files do not belong together (U02)"; echo ""; echo "No changes were made."; exit 1; }

step() { echo "step $1/5 $2..."; }
ok() { echo "          ok"; }
info() { echo "          $1"; }
ROOT_RW=yes
UPD_CHANGED= UPD_ABSENT= UPD_FROM=

if [ "${1:-}" = --undo ]; then
    info "unfinished update found"
    remount_rw && remount_root_rw
    _state=$(get_line "$JOURNAL" state)
    if undo_update; then
        if [ "$_state" = ready ]; then info "temporary files removed"; else info "previous version restored: v$(installed_release)"; fi
        remount_ro
        exit 0
    fi
    remount_ro
    info "undo incomplete"
    exit 1
fi

# $1 = code, $2 = detail, $3 = nothing | undo
quit() {
    _undo=ok
    if [ "$3" = undo ]; then undo_update || _undo=failed
    else
        clear_staged
        rm -f "$JOURNAL"
        rm -rf "$UPD/prev" "$UPD/run"
        [ -f "$INSTALLED" ] || rm -rf "$UPD"
        sync 2>/dev/null
    fi
    remount_ro
    debug_log "FAIL update $1 $2"
    echo "          error"
    echo ""
    if [ "$_undo" = failed ]; then
        echo "Error: undo incomplete (U12)"
        echo "The unit has files of two versions."
        echo ""
        echo "Do not reboot the HU yet."
        echo "Select 'Uninstall', then reboot and install again."
        exit 1
    fi
    case "$1" in
        U01) echo "Error: no SD card found (U01)"; echo "Insert the SD card with the new package and try again." ;;
        U02) echo "Error: the package on the SD card is incomplete (U02)"; echo "$2" ;;
        U03) echo "Error: the patch is not installed (U03)"; echo "Select 'Install' instead." ;;
        U04) echo "Error: another or older patch is installed (U04)"; echo "Remove it with its own menu first." ;;
        U05) echo "Error: the SD card has an older version (U05)"; echo "Installed: v$UPD_FROM, SD card: v$CPVC_RELEASE."; echo "To go back, select 'Uninstall', reboot,"; echo "copy the old menu files and install again." ;;
        U07) echo "Error: this package does not support your firmware (U07)"; echo "Your installed version keeps working." ;;
        U10) echo "Error: copy failed (U10)"; echo "Check that the SD card is readable and storage is not full." ;;
        U11) echo "Error: switching to the new version failed (U11)"; echo "A file could not be replaced." ;;
        U13) echo "Error: v$UPD_FROM needs a new install once (U13)"; echo "Select 'Uninstall', reboot, then select 'Install'."; echo "After that, updates work from this menu." ;;
        U14) echo "Error: the installed version is not complete (U14)"; echo "$2"; echo "Select 'Uninstall', reboot, then select 'Install'." ;;
    esac
    echo ""
    if [ "$3" = undo ]; then echo "All changes were undone. v$UPD_FROM is still installed."; else echo "No changes were made."; fi
    exit 1
}

active() {
    case "$1" in
        tel) [ "$_phone" = yes ] ;;
        orig) [ "$_phone" = yes ] && ! _is_wrapper "$MMIPOD" ;;
        hook) [ "$_phone" = yes ] || [ "$_own" = yes ] ;;
        *) return 0 ;;
    esac
}

step 1 "checking sd and unit"
detect_hu && hu_tested || quit U07 "" nothing
info "$HU_VERSION $HU_VARIANT"
find_sd || quit U01 "" nothing
_problem=$(payload_ok) || quit U02 "$_problem" nothing
package_fits || quit U02 "The scripts do not match the package list." nothing
v1_present && quit U04 "" nothing
old_full_present && quit U04 "" nothing
UPD_FROM=$(installed_release)
[ -f "$STATE/active" ] && [ -n "$UPD_FROM" ] || quit U03 "" nothing
info "installed: v$UPD_FROM"
info "SD card:   v$CPVC_RELEASE"
_have=$(ver_num "$UPD_FROM") _new=$(ver_num "$CPVC_RELEASE")
[ "$_new" -ge "$_have" ] || quit U05 "" nothing
[ -s "$INSTALLED" ] && [ "$_have" -ge "$(ver_num "$(get_line "$SD_PKG" min_from)")" ] || quit U13 "" nothing
patch_owned || quit U14 "The backups of the original files are not valid." nothing
_valid_runhmi "$RUN_HMI" && [ "$(_bridge_count "$RUN_HMI")" = 1 ] && [ "$(_cover_count "$RUN_HMI")" = 1 ] || quit U14 "runHMI.sh is not as expected." nothing
grep -q "^v2/$HU_REGION$" "$STATE/cpvc-variant" 2>/dev/null || quit U14 "The region of the unit changed." nothing
_dest=no; dest_wanted && _dest=yes
_phone=no; phone_wanted && _phone=yes
_own=no; _own_wrapper "$MMIPOD" && _own=yes
[ "$_own" = no ] || _stock_mmipod "$MM_ORIG" || quit U14 "The original mm-ipod is damaged." nothing
JAR_KIND=$(jar_kind)
ok

step 2 "preparing v$CPVC_RELEASE"
remount_rw && remount_root_rw || quit U10 "write" nothing
clear_staged
rm -rf "$UPD/prev"
[ "$_own" = no ] || chmod 755 "$MM_ORIG" 2>/dev/null || quit U10 "mm-ipod.orig" nothing
[ -f "$KEEPALIVE" ] || touch "$KEEPALIVE" || quit U10 "keepalive" nothing
write_unit "$STATE/.tmp/unit" "$JAR_KIND" "$_phone" || quit U10 "unit" nothing
build_iap2 "$(iap2_base)" "$STATE/.tmp/iap2.new" "$_dest" "$_phone" && _iap2_complete "$STATE/.tmp/iap2.new" "$_dest" "$_phone" || quit U10 "iap2" nothing
for _n in $UPD_ORDER; do
    active "$_n" || continue
    upd_target "$_n" || quit U10 "$_n" nothing
    [ "$_n" = hook ] && [ "$_phone" = no ] && T_SRC="$MM_ORIG"
    _same_file "$T_SRC" "$T_DEST" && { [ "$_n" != hook ] || [ -x "$T_DEST" ]; } && continue
    cp "$T_SRC" "$T_DEST.cpvc-new" 2>/dev/null && _same_file "$T_SRC" "$T_DEST.cpvc-new" || quit U10 "$_n" nothing
    [ -z "$T_MODE" ] || chmod "$T_MODE" "$T_DEST.cpvc-new" 2>/dev/null || quit U10 "$_n" nothing
    UPD_CHANGED="$UPD_CHANGED $_n"
    [ -e "$T_DEST" ] || UPD_ABSENT="$UPD_ABSENT $_n"
done
UPD_CHANGED=${UPD_CHANGED# } UPD_ABSENT=${UPD_ABSENT# }
ok
if [ -z "$UPD_CHANGED" ] && [ "$_have" = "$_new" ]; then
    clear_staged
    rm -rf "$UPD/run"
    remount_ro
    echo ""
    echo "Everything ok. v$CPVC_RELEASE is already up to date."
    echo "No changes were made."
    echo ""
    echo "Made by xPaiiN <3"
    exit 0
fi

step 3 "saving v$UPD_FROM"
mkdir -p "$UPD/prev" || quit U10 "prev" nothing
for _n in $UPD_CHANGED; do
    case " $UPD_ABSENT " in *" $_n "*) continue ;; esac
    upd_target "$_n"
    cp "$T_DEST" "$UPD/prev/$_n" 2>/dev/null && _same_file "$T_DEST" "$UPD/prev/$_n" || quit U10 "$_n" nothing
done
cp "$INSTALLED" "$UPD/prev/installed" 2>/dev/null && _same_file "$INSTALLED" "$UPD/prev/installed" || quit U10 "installed" nothing
write_journal ready || quit U10 "journal" nothing
sync 2>/dev/null
info "kept until the update is complete"
ok

step 4 "switching to v$CPVC_RELEASE"
write_journal switch || quit U10 "journal" nothing
sync 2>/dev/null
for _n in $UPD_CHANGED; do
    upd_target "$_n"
    mv "$T_DEST.cpvc-new" "$T_DEST" 2>/dev/null || quit U11 "$_n" undo
done
sync 2>/dev/null
ok

step 5 "verifying"
for _n in $UPD_ORDER; do
    active "$_n" || continue
    upd_target "$_n"
    [ "$_n" = orig ] && continue
    [ "$_n" = hook ] && [ "$_phone" = no ] && T_SRC="$MM_ORIG"
    _same_file "$T_SRC" "$T_DEST" || quit U11 "$_n" undo
    [ "$_n" != hook ] || [ -x "$T_DEST" ] || quit U11 "$_n" undo
done
if [ "$_phone" = yes ]; then { _stock_mmipod "$MM_ORIG" && [ -x "$MM_ORIG" ]; } || quit U11 "orig" undo; fi
write_installed "$JAR_KIND" "$_phone" || quit U11 "release note" undo
sync 2>/dev/null
rm -f "$JOURNAL" || quit U11 "journal" undo
sync 2>/dev/null
rm -f "$STATE/.tmp/unit" "$STATE/.tmp/iap2.new"
rm -rf "$UPD/prev" "$UPD/run"
debug_log "updated $UPD_FROM -> $CPVC_RELEASE"
remount_ro
ok

echo ""
if [ "$_have" = "$_new" ]; then echo "Everything ok. v$CPVC_RELEASE was repaired :)"
else echo "Everything ok. Updated from v$UPD_FROM to v$CPVC_RELEASE :)"
fi
echo "Unplug the iPhone and reboot the HU now"
echo "(Hold volume/power knob 12 sec)"
echo ""
echo "Made by xPaiiN <3"
echo "github.com/xPaiiN/mst2-carplay-vc"
exit 0
