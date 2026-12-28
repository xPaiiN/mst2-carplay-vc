#!/bin/sh
# Made by xPaiiN <3
# github.com/xPaiiN/mst2-carplay-vc
# v3.0
CPVC_API=30
: "${CPVC_ROOT:=}"
TSD="${CPVC_ROOT}/tsd"
STATE="$TSD/var/carplayvc"
RUN_HMI="$TSD/hmi/runHMI.sh"
RUN_HMI_TMP="$TSD/hmi/runHMI.sh.cpvc-new"
VAULT="$TSD/var/persistence/.persistence.vault"
CPU_CONF="$TSD/etc/system/cpu.conf"
IAP2="$TSD/var/sal/carplay/iap2.cfg"
IAP2_ETC="$TSD/etc/sal/carplay/iap2.cfg"
JAR_DIR="$TSD/hmi/HMI/jar"
JAR_DEST="$JAR_DIR/cpvc-bridge.jar"
LIB_DIR="$TSD/lib/carplayvc"
COVER_DEST="$LIB_DIR/cpvc-cover-elf"
KEEPALIVE="$STATE/cpvc-keepalive"
COVER_RUN=/tsd/lib/carplayvc/cpvc-cover-elf
KEEPALIVE_RUN=/tsd/var/carplayvc/cpvc-keepalive
COVER_NAME=cpvc-cover-elf
TEL_NAME=cpvc-tel-lib.so
TEL_DEST="$LIB_DIR/$TEL_NAME"
HOOK_NAME=cpvc-hook-ipod-mm
UNIT="$STATE/unit"
UPD="$LIB_DIR/.upd"
JOURNAL="$UPD/journal"
INSTALLED="$UPD/installed"
MMIPOD="${CPVC_ROOT}/usr/sbin/mm-ipod"
MM_ORIG="${CPVC_ROOT}/usr/sbin/mm-ipod.orig"
IPOD_DRV="${CPVC_ROOT}/lib/dll/ipod-drvr-iap2.so"
# The phone library was built for exactly these two system files.
MMIPOD_SIZE=40541
IPOD_DRV_SIZE=771102
RAMDISK="${CPVC_ROOT}/ramdisk"
SYSTEM_BASE="$TSD/etc/persistence/esd"
SYSTEM_SCRIPTS="$SYSTEM_BASE/scripts"
ESD_NAME=mibstd2-carplay-vc.esd
SYSTEM_ESD="$SYSTEM_BASE/$ESD_NAME"
SYSTEM_FILES="cpvc_lib.sh cpvc_install.sh cpvc_install_debug.sh cpvc_uninstall.sh cpvc_state.sh cpvc_logs.sh cpvc_check.sh cpvc_update.sh cpvc_apply.sh"
PAYLOAD_NAMES="cpvc-bridge-base.jar cpvc-bridge-eu.jar cpvc-bridge-na.jar cpvc-bridge-cn.jar $COVER_NAME $TEL_NAME $HOOK_NAME"
PAYLOAD_FILES="$JAR_DEST $COVER_DEST $KEEPALIVE $TEL_DEST"
OWNER_MARKERS="active cpvc-variant iap2-original-missing iap2-original-empty cpvc-keepalive"
MARKERS="$OWNER_MARKERS debug-enabled"
# HMI builds allowed with this JAR, as <VERSION>:<region>.
TESTED_HMI="H29.344.66:eu H29.344.66:na H29.344.66:cn H29.319.120:eu H29.319.120:na H29.319.120:cn H29.319.93:eu H29.319.93:na H29.319.93:cn H29.319.76:eu H29.319.76:na H29.319.76:cn"
# Builds allowed for PQ and for units whose type is not readable; they also need TESTED_HMI.
TESTED_PQ="H29.344.66 H29.319.120 H29.319.93 H29.319.76"
# Other patches that replace the same stock classes.
CONFLICT_JARS="AAtoKombi.jar"
CPVC_RELEASE=3.0
CPVC_TITLE="MST2 CarPlay VC v$CPVC_RELEASE"
DEBUG=no
CPVC_STRICT_SD=no
SD_ROOT= SD_PKG= PAYLOAD= SD_BACKUP= SD_SCRIPTS= SD_ESD=
HU_VERSION= HU_VARIANT= HU_REGION= HU_PLATFORM= HU_NAV= HU_TRAIN=
IAP2_WAS_FILE=unset IAP2_WAS_EMPTY=no

debug_log() {
    [ "$DEBUG" = yes ] || return 0
    mkdir -p "$STATE" 2>/dev/null || return 0
    [ ! -e "$STATE/cpvc-script-output.log" ] || [ -f "$STATE/cpvc-script-output.log" ] || return 0
    echo "$*" >> "$STATE/cpvc-script-output.log" 2>/dev/null || :
}

remount_rw() {
    if [ -z "$CPVC_ROOT" ]; then
        mount -o rw,remount "$TSD" >/dev/null 2>&1 || return 1
    fi
    mkdir -p "$STATE/.tmp" "$LIB_DIR" "$JAR_DIR" "$SYSTEM_SCRIPTS" "$TSD/var/sal/carplay" 2>/dev/null || return 1
    echo rw > "$STATE/.rwtest" 2>/dev/null || return 1
    rm -f "$STATE/.rwtest" 2>/dev/null
}

tsd_rw() {
    [ -n "$CPVC_ROOT" ] && return 0
    mount -o rw,remount "$TSD" >/dev/null 2>&1
}

remount_root_rw() {
    [ -n "$CPVC_ROOT" ] && return 0
    mount -o rw,remount / >/dev/null 2>&1
}

remount_ro() {
    [ -n "$CPVC_ROOT" ] && return 0
    mount -o ro,remount "$TSD" >/dev/null 2>&1
    [ "${ROOT_RW:-no}" = yes ] && mount -o ro,remount / >/dev/null 2>&1
    return 0
}

file_size() {
    [ -f "$1" ] || { echo 0; return 0; }
    _s=$(ls -l "$1" 2>/dev/null | awk 'NR==1 {print $5}' 2>/dev/null)
    case "$_s" in ''|*[!0-9]*) echo 0 ;; *) echo "$_s" ;; esac
}

_same_file() {
    cmp "$1" "$2" >/dev/null 2>&1
}

atomic_copy() {
    [ -f "$1" ] && [ -s "$1" ] || return 1
    _tmp="$2.cpvc-new"
    rm -f "$_tmp" 2>/dev/null
    cp "$1" "$_tmp" 2>/dev/null || { rm -f "$_tmp" 2>/dev/null; return 1; }
    [ -s "$_tmp" ] || { rm -f "$_tmp" 2>/dev/null; return 1; }
    [ "$(file_size "$1")" = "$(file_size "$_tmp")" ] || { rm -f "$_tmp" 2>/dev/null; return 1; }
    mv "$_tmp" "$2" 2>/dev/null || { rm -f "$_tmp" 2>/dev/null; return 1; }
    return 0
}

# Like atomic_copy, but the file can already be executed when it takes its place.
atomic_program() {
    _tmp="$2.cpvc-new"
    rm -f "$_tmp" 2>/dev/null
    if [ -s "$1" ] && cp "$1" "$_tmp" 2>/dev/null && _same_file "$1" "$_tmp" && chmod 755 "$_tmp" 2>/dev/null && mv "$_tmp" "$2" 2>/dev/null; then return 0; fi
    rm -f "$_tmp" 2>/dev/null
    return 1
}

_valid_runhmi() {
    [ -f "$1" ] && [ -s "$1" ] && grep -q '^BOOTCLASSPATH=' "$1" 2>/dev/null &&
        grep -q 'de.vw.mib.MIBMain' "$1" 2>/dev/null && sh -n "$1" 2>/dev/null
}

# Some PQ units report a ZR variant; only the train name tells them apart. Unknown means media only.
detect_hu() {
    HU_VERSION= HU_VARIANT= HU_REGION= HU_PLATFORM= HU_NAV= HU_TRAIN=
    [ -s "$VAULT" ] && HU_TRAIN=$(awk '/46924065 401 25/ {print $4}' "$VAULT" 2>/dev/null | sed 's/[^[:print:]]//g')
    [ -s "$RUN_HMI" ] || return 1
    HU_VERSION=$(awk 'NR<=10 && /^VERSION=/ {v=$0; sub(/^VERSION=/, "", v); sub(/\r$/, "", v); sub(/[[:space:]]+$/, "", v); print v; exit}' "$RUN_HMI" 2>/dev/null)
    HU_VARIANT=$(awk '/^# HMI Variant: / {v=$0; sub(/^# HMI Variant: /, "", v); sub(/\r$/, "", v); sub(/[[:space:]]+$/, "", v); print v; exit}' "$RUN_HMI" 2>/dev/null)
    case "$HU_VARIANT" in
        STD2Nav_EU)     HU_REGION=eu HU_PLATFORM=mqb HU_NAV=yes ;;
        STD2Plus_EU)    HU_REGION=eu HU_PLATFORM=mqb HU_NAV=no ;;
        STD2Nav_NAR)    HU_REGION=na HU_PLATFORM=mqb HU_NAV=yes ;;
        STD2Plus_NAR)   HU_REGION=na HU_PLATFORM=mqb HU_NAV=no ;;
        STD2Nav_CHN)    HU_REGION=cn HU_PLATFORM=mqb HU_NAV=yes ;;
        STD2Plus_CHN)   HU_REGION=cn HU_PLATFORM=mqb HU_NAV=no ;;
        STD2GPNav_CHN)  HU_REGION=cn HU_PLATFORM=mqb HU_NAV=yes ;;
        STD2NavPQ_EU)   HU_REGION=eu HU_PLATFORM=pq HU_NAV=yes ;;
        STD2PlusPQ_EU)  HU_REGION=eu HU_PLATFORM=pq HU_NAV=no ;;
        STD2NavPQ_NAR)  HU_REGION=na HU_PLATFORM=pq HU_NAV=yes ;;
        STD2PlusPQ_NAR) HU_REGION=na HU_PLATFORM=pq HU_NAV=no ;;
        STD2NavPQ_CHN)  HU_REGION=cn HU_PLATFORM=pq HU_NAV=yes ;;
        STD2PlusPQ_CHN) HU_REGION=cn HU_PLATFORM=pq HU_NAV=no ;;
        *) HU_REGION=unknown HU_PLATFORM=unknown HU_NAV=no; return 1 ;;
    esac
    case "$HU_TRAIN" in *_PQ_*) HU_PLATFORM=pq ;; *_ZR_*) ;; *) HU_PLATFORM=unknown ;; esac
    [ -n "$HU_VERSION" ] || return 1
    return 0
}

hu_tested() {
    if [ "$HU_PLATFORM" != mqb ]; then
        case " $TESTED_PQ " in *" $HU_VERSION "*) ;; *) return 1 ;; esac
    fi
    for _t in $TESTED_HMI; do
        [ "$_t" = "$HU_VERSION:$HU_REGION" ] && return 0
    done
    return 1
}

# Share to External Maps: ZR and PQ with factory navigation in EU and NA. On CN it leaves a black CarPlay screen.
dest_wanted() {
    [ "$HU_PLATFORM" = mqb ] || [ "$HU_PLATFORM" = pq ] || return 1
    [ "$HU_NAV" = yes ] || return 1
    [ "$HU_REGION" = eu ] || [ "$HU_REGION" = na ]
}

# Song info for the AUDIO box replaces classes that differ between HMI builds. Only builds whose classes were checked
# get them, everything else runs without.
jar_kind() {
    case "$HU_VERSION:$HU_REGION:$HU_PLATFORM" in
        H29.344.66:eu:mqb|H29.319.120:eu:mqb|H29.319.120:eu:pq) echo eu ;;
        H29.319.93:na:pq) echo na ;;
        H29.319.93:cn:pq) echo cn ;;
        *) echo base ;;
    esac
}

_is_wrapper() {
    [ -s "$1" ] && grep -q 'mm-ipod\.orig' "$1" 2>/dev/null
}

_own_wrapper() {
    [ -s "$1" ] && grep -q '^CPVC_HOOK=public$' "$1" 2>/dev/null
}

_stock_mmipod() {
    ! _is_wrapper "$1" && [ "$(file_size "$1")" = "$MMIPOD_SIZE" ]
}

# Phone functions: ZR only, and only with the system files the library was built for.
phone_wanted() {
    [ "$HU_PLATFORM" = mqb ] || return 1
    if _is_wrapper "$MMIPOD"; then _stock_mmipod "$MM_ORIG" || return 1; else _stock_mmipod "$MMIPOD" || return 1; fi
    [ "$(file_size "$IPOD_DRV")" = "$IPOD_DRV_SIZE" ]
}

restore_mmipod() {
    _own_wrapper "$MMIPOD" || return 0
    _mm="$MM_ORIG"
    if ! _stock_mmipod "$_mm"; then
        [ -n "$SD_BACKUP" ] && _stock_mmipod "$SD_BACKUP/mm-ipod" || return 1
        _mm="$SD_BACKUP/mm-ipod"
    fi
    atomic_program "$_mm" "$MMIPOD" && _stock_mmipod "$MMIPOD"
}

# "<name> <value>" lines of the package list, the journal and the installed note.
get_line() {
    [ -s "$1" ] && awk -v k="$2" '$1==k {$1=""; sub(/^ /, ""); print; exit}' "$1" 2>/dev/null
}

# 3.1 -> 30100; anything that is no version -> 0
ver_num() {
    case "$1" in ''|.*|*.|*..*|*[!0-9.]*) echo 0; return ;; esac
    _va=${1%%.*}; _vr=${1#*.}; [ "$_vr" = "$1" ] && _vr=0
    _vb=${_vr%%.*}; _vc=${_vr#*.}; [ "$_vc" = "$_vr" ] && _vc=0
    _vc=${_vc%%.*}
    echo $((_va * 10000 + _vb * 100 + _vc))
}

installed_release() {
    _ir=$(get_line "$INSTALLED" release)
    if [ -n "$_ir" ]; then echo "$_ir"
    elif patch_present; then echo 2.0
    fi
}

write_unit() {
    _icons=no
    # The menu icons are numbers of the stock picture file; checked for this build and brand only.
    case "$HU_VERSION:$HU_REGION:$HU_TRAIN" in H29.344.66:eu:*_SE_ZR_*) _icons=yes ;; esac
    _box=yes; [ "$2" = base ] && _box=no
    _navi=no; dest_wanted && _navi=yes
    {
        echo "release=$CPVC_RELEASE"
        echo "hmi=$HU_VERSION"
        echo "platform=$HU_PLATFORM"
        echo "phone=$3"
        echo "audiobox=$_box"
        echo "icons=$_icons"
        echo "navigation=$_navi"
        echo "train=$HU_TRAIN"
    } > "$1" 2>/dev/null
}

write_installed() {
    mkdir -p "$UPD" 2>/dev/null
    {
        echo "release $CPVC_RELEASE"
        echo "jar $1"
        echo "phone $2"
        echo "size_bridge $(file_size "$JAR_DEST")"
        echo "size_cover $(file_size "$COVER_DEST")"
        echo "size_tel $(file_size "$TEL_DEST")"
        echo "end 1"
    } > "$INSTALLED.cpvc-new" 2>/dev/null
    grep -q '^end 1$' "$INSTALLED.cpvc-new" 2>/dev/null && mv "$INSTALLED.cpvc-new" "$INSTALLED" 2>/dev/null
}

v1_present() {
    grep -q -e 'mst2-carplay-vc\.jar' -e 'cpvc-cover-bridge' "$RUN_HMI" 2>/dev/null && return 0
    [ -f "$JAR_DIR/mst2-carplay-vc.jar" ] || [ -f "$LIB_DIR/cpvc-cover-bridge" ]
}

old_full_present() {
    grep -q -e 'carplayvc' -e 'cpvc-' "$CPU_CONF" 2>/dev/null && return 0
    ! _own_wrapper "$MMIPOD" && grep -q -e 'carplayvc' -e 'cpvc-' -e 'mm-ipod\.orig' "$MMIPOD" 2>/dev/null && return 0
    grep 'cpvc-[a-z-]*\.jar' "$RUN_HMI" 2>/dev/null | grep -q -v 'cpvc-bridge\.jar' && return 0
    for _f in "$JAR_DIR"/cpvc-*.jar "$LIB_DIR"/* "$STATE"/*.so "$STATE"/*-elf; do
        [ -f "$_f" ] || continue
        case "$_f" in
            "$JAR_DEST"*|"$COVER_DEST"*|"$TEL_DEST"*|"$LIB_DIR/cpvc-cover-bridge"*) ;;
            *) return 0 ;;
        esac
    done
    return 1
}

conflicts_found() {
    CONFLICTS=
    for _j in $CONFLICT_JARS; do
        grep -q "$_j" "$RUN_HMI" 2>/dev/null && CONFLICTS="$CONFLICTS $_j"
    done
    CONFLICTS=${CONFLICTS# }
    [ -n "$CONFLICTS" ]
}

_iap2_has_accessory() {
    [ -f "$1" ] && [ -s "$1" ] && grep -q '^\[accessory\]' "$1" 2>/dev/null
}

_valid_iap2() {
    _iap2_has_accessory "$1" && grep -q '^\[medialib\]' "$1" 2>/dev/null &&
        grep -q '^\[nowplaying\]' "$1" 2>/dev/null && grep -q '^\[commands\]' "$1" 2>/dev/null &&
        grep -q '^\[communications\]' "$1" 2>/dev/null
}

_iap2_patched() {
    [ -f "$1" ] || return 1
    awk '
        {sub(/\r$/, "")}
        /^\[medialib\]/{s="media"; next}
        /^\[nowplaying\]/{s="now"; next}
        /^\[communications\]/{s="comm"; next}
        /^\[commands\]/{s="cmd"; next}
        /^\[power\]/{s="power"; next}
        /^\[destination\]/{s="dest"; next}
        /^\[ident\]/{s="ident"; next}
        /^\[/{s=""; next}
        s=="media" && /^enable=yes$/{ok=1}
        s=="now" && /^enable=yes$/{ok=1}
        s=="comm" && (/^lists=yes$/ || /^recentslistmax=25$/ || /^recentslistcombine=yes$/){ok=1}
        s=="cmd" && (/^iap2_nowplay_set=yes$/ || /^iap2_medialib_/ && /=yes$/ || /^iap2_communications_/ && /=yes$/){ok=1}
        s=="power" && /BatteryChargingState,BatteryChargeLevel$/{ok=1}
        s=="dest" && /^enable=yes$/{ok=1}
        s=="ident" && /^recvmsgs=.*0x5204/{ok=1}
        END{exit ok?0:1}
    ' "$1" 2>/dev/null
}

_stock_iap2() {
    _valid_iap2 "$1" && ! _iap2_patched "$1"
}

_iap2_complete() {
    _valid_iap2 "$1" || return 1
    awk -v dest="$2" -v phone="$3" '
        {sub(/\r$/, "")}
        /^\[medialib\]/{s="media"; next}
        /^\[nowplaying\]/{s="now"; next}
        /^\[commands\]/{s="cmd"; next}
        /^\[destination\]/{s="dest"; next}
        /^\[communications\]/{s="comm"; next}
        /^\[/{s=""; next}
        s=="media" && /^enable=yes$/{media=1}
        s=="now" && /^enable=yes$/{now=1}
        s=="cmd" && /^iap2_nowplay_set=yes$/{nowplay=1}
        s=="cmd" && /^iap2_medialib_/ {media_cmd=1; if ($0 !~ /=yes$/) media_bad=1}
        s=="cmd" && /^iap2_communications_/ {call=1; if ($0 !~ /=yes$/) call_bad=1}
        s=="comm" && /^lists=yes$/{lists=1}
        s=="dest" && /^enable=yes$/{d=1}
        END{
            ok=media && now && nowplay && media_cmd && !media_bad
            if (dest=="yes") ok=ok && d; else ok=ok && !d
            if (phone=="yes") ok=ok && lists && call && !call_bad; else ok=ok && !lists
            exit ok ? 0 : 1
        }
    ' "$1" 2>/dev/null
}

build_iap2() {
    _iap2_has_accessory "$1" || return 1
    awk -v dest="$3" -v phone="$4" '
        {sub(/\r$/, "")}
        /^\[/{
            sec=""
            if ($0=="[medialib]") sec="media"
            if ($0=="[nowplaying]") sec="now"
            if ($0=="[commands]") sec="cmd"
            if ($0=="[communications]") sec="comm"
            if ($0=="[power]") sec="power"
            if ($0=="[destination]") {sec="dest"; sawdest=1}
            print; next
        }
        sec=="media" && /^enable=no$/{print "enable=yes"; next}
        sec=="now" && /^enable=no$/{print "enable=yes"; next}
        sec=="cmd" && /^iap2_nowplay_set=no$/{print "iap2_nowplay_set=yes"; next}
        sec=="cmd" && /^iap2_medialib_/ && /=no$/{sub(/=no$/, "=yes"); print; next}
        phone=="yes" && sec=="comm" && /^lists=no$/{print "lists=yes"; next}
        phone=="yes" && sec=="comm" && /^recentslistmax=0$/{print "recentslistmax=25"; next}
        phone=="yes" && sec=="comm" && /^recentslistcombine=no$/{print "recentslistcombine=yes"; next}
        phone=="yes" && sec=="power" && /^types=MaximumCurrentDrawnFromAccessory,DeviceBatteryWillChargeIfPowerIsPresent$/{print $0 ",BatteryChargingState,BatteryChargeLevel"; next}
        phone=="yes" && sec=="cmd" && /^iap2_communications_/ && /=no$/{sub(/=no$/, "=yes"); print; next}
        dest=="yes" && sec=="dest" && /^enable=no$/{print "enable=yes"; next}
        dest!="yes" && sec=="dest" && /^enable=yes$/{print "enable=no"; next}
        {print}
        END{
            if (dest=="yes" && !sawdest) {print "[destination]"; print "enable=yes"}
        }
    ' "$1" > "$2" 2>/dev/null || { rm -f "$2"; return 1; }
    [ -s "$2" ] && _valid_iap2 "$2" || return 1
    _ac=$(grep -c '^\[accessory\]' "$2" 2>/dev/null) || _ac=0
    [ "$_ac" = 1 ]
}

_bridge_count() {
    [ -f "$1" ] || { echo 0; return; }
    _bc=$(grep -c 'cpvc-bridge\.jar' "$1" 2>/dev/null) || _bc=0
    echo "$_bc"
}

_cover_count() {
    [ -f "$1" ] || { echo 0; return; }
    _cc=$(grep -c 'cpvc-cover-elf' "$1" 2>/dev/null) || _cc=0
    echo "$_cc"
}

_stock_runhmi() {
    _valid_runhmi "$1" && [ "$(_bridge_count "$1")" = 0 ] && [ "$(_cover_count "$1")" = 0 ]
}

strip_runhmi() {
    [ -f "$1" ] || return 1
    awk '{
        if ($0 ~ /cpvc-bridge\.jar/ || $0 ~ /cpvc-cover-elf/) next
        print
    }' "$1"
}

build_runhmi() {
    rm -f "$2" "$2.clean" || return 1
    strip_runhmi "$1" > "$2.clean" 2>/dev/null || return 1
    _line=$(awk '/^BOOTCLASSPATH=/{n=NR} END{print n+0}' "$2.clean" 2>/dev/null)
    [ "${_line:-0}" -gt 0 ] 2>/dev/null || { rm -f "$2.clean"; return 1; }
    awk -v n="$_line" -v cover="$COVER_RUN" -v keep="$KEEPALIVE_RUN" '{
        print
        if (NR == n) {
            print "BOOTCLASSPATH=\"$BOOTCLASSPATH -Xbootclasspath/p:$MIBJAR/cpvc-bridge.jar\""
            print "[ -x \"" cover "\" ] && ( while [ -f \"" keep "\" ]; do \"" cover "\" </dev/null >/dev/null 2>&1; sleep 10; done ) </dev/null >/dev/null 2>&1 &"
        }
    }' "$2.clean" > "$2" 2>/dev/null
    _rc=$?
    rm -f "$2.clean"
    [ "$_rc" = 0 ] && [ -s "$2" ] && _valid_runhmi "$2" || return 1
    [ "$(_bridge_count "$2")" = 1 ] && [ "$(_cover_count "$2")" = 1 ]
}

find_sd() {
    SD_ROOT= SD_PKG= PAYLOAD= SD_BACKUP= SD_SCRIPTS= SD_ESD=
    case "$0" in */*) _self="${0%/*}" ;; *) _self=. ;; esac
    _seen=:
    for _root in "${CPVC_SD_ROOT:-}" "$_self/../../.." "${CPVC_ROOT}/media/mp001" "${CPVC_ROOT}/media/mp000"; do
        [ -n "$_root" ] || continue
        _rr=$(cd "$_root" 2>/dev/null && pwd 2>/dev/null) || continue
        case "$_seen" in *"$_rr:"*) continue ;; esac
        _seen="$_seen$_rr:"
        if [ -d "$_rr/custom/greenmenu/scripts" ]; then
            SD_ROOT="$_rr"; SD_PKG="$_rr/custom/cpvc-package.txt"; PAYLOAD="$_rr/custom/cpvc"; SD_BACKUP="$_rr/backup/carplay-vc"
            SD_SCRIPTS="$_rr/custom/greenmenu/scripts"; SD_ESD="$_rr/custom/greenmenu/$ESD_NAME"
            if [ "$CPVC_STRICT_SD" = yes ]; then
                payload_ok >/dev/null 2>&1 && package_fits || continue
            fi
            return 0
        fi
    done
    return 1
}

# First problem of the package on the card, as text.
payload_ok() {
    grep -q '^end 1$' "$SD_PKG" 2>/dev/null || { echo "custom/cpvc-package.txt is missing."; return 1; }
    [ "$(get_line "$SD_PKG" format)" = 1 ] || { echo "custom/cpvc-package.txt has an unknown format."; return 1; }
    for _n in $PAYLOAD_NAMES; do
        grep -q "^file custom/cpvc/$_n [0-9]" "$SD_PKG" 2>/dev/null || { echo "$_n is not on the package list."; return 1; }
    done
    while read _k _p _z; do
        [ "$_k" = file ] || continue
        [ "$(file_size "$SD_ROOT/$_p")" = "$_z" ] || { echo "$_p is missing or damaged."; return 1; }
    done < "$SD_PKG"
    grep -q 'screen carplay-vc ' "$SD_ESD" 2>/dev/null || { echo "custom/greenmenu/$ESD_NAME is wrong."; return 1; }
    for _s in $SYSTEM_FILES; do
        [ -s "$SD_SCRIPTS/$_s" ] && sh -n "$SD_SCRIPTS/$_s" 2>/dev/null || { echo "$_s is missing or damaged."; return 1; }
    done
}

package_fits() {
    [ "$(get_line "$SD_PKG" release)" = "$CPVC_RELEASE" ]
}

write_report() {
    [ -n "$SD_ROOT" ] || return 1
    _rep="$SD_ROOT/custom/report"
    mkdir -p "$_rep" 2>/dev/null || return 1
    {
        echo "$CPVC_TITLE - not installed"
        echo "hmi: ${HU_VERSION:-unknown}  variant: ${HU_VARIANT:-unknown}  train: ${HU_TRAIN:-unknown}"
        echo "reason: $1"
        echo "please attach this folder to a GitHub issue"
    } > "$_rep/cpvc-report.txt" 2>/dev/null || return 1
    cp "$RUN_HMI" "$_rep/runHMI.sh" 2>/dev/null
    ls -l "$TSD/hmi/ifs" > "$_rep/hmi-ifs.txt" 2>/dev/null
    return 0
}

backup_runhmi() {
    mkdir -p "$STATE/.tmp" 2>/dev/null
    [ -n "$SD_BACKUP" ] && mkdir -p "$SD_BACKUP" 2>/dev/null
    strip_runhmi "$RUN_HMI" > "$STATE/.tmp/runhmi.stock" 2>/dev/null || return 1
    _stock_runhmi "$STATE/.tmp/runhmi.stock" || return 1
    if [ -f "$RUN_HMI.bak" ]; then _stock_runhmi "$RUN_HMI.bak" || return 1; else atomic_copy "$STATE/.tmp/runhmi.stock" "$RUN_HMI.bak" || return 1; fi
    if [ -n "$SD_BACKUP" ]; then
        if [ -f "$SD_BACKUP/runHMI.sh" ]; then _stock_runhmi "$SD_BACKUP/runHMI.sh" || return 1; else atomic_copy "$STATE/.tmp/runhmi.stock" "$SD_BACKUP/runHMI.sh" || return 1; fi
    fi
    rm -f "$STATE/.tmp/runhmi.stock"
}

backup_iap2() {
    mkdir -p "$STATE/.tmp" 2>/dev/null
    [ -n "$SD_BACKUP" ] && mkdir -p "$SD_BACKUP" 2>/dev/null
    if [ ! -f "$STATE/iap2-original-missing" ] && [ ! -f "$STATE/iap2-original-empty" ]; then
        [ -s "$IAP2" ] || return 1
        if [ -f "$IAP2.bak" ]; then _stock_iap2 "$IAP2.bak" || return 1; else atomic_copy "$IAP2" "$IAP2.bak" || return 1; fi
        if [ -n "$SD_BACKUP" ]; then
            if [ -f "$SD_BACKUP/iap2.cfg" ]; then _stock_iap2 "$SD_BACKUP/iap2.cfg" || return 1; else atomic_copy "$IAP2.bak" "$SD_BACKUP/iap2.cfg" || return 1; fi
        fi
    fi
}

backup_mmipod() {
    _stock_mmipod "$MMIPOD" || return 1
    _same_file "$MMIPOD" "$MM_ORIG" || atomic_program "$MMIPOD" "$MM_ORIG" || return 1
    chmod 755 "$MM_ORIG" 2>/dev/null || return 1
    _same_file "$MMIPOD" "$MM_ORIG" || return 1
    if [ -n "$SD_BACKUP" ] && ! _same_file "$MMIPOD" "$SD_BACKUP/mm-ipod"; then
        mkdir -p "$SD_BACKUP" 2>/dev/null
        atomic_copy "$MMIPOD" "$SD_BACKUP/mm-ipod" || return 1
    fi
}

# The original iap2.cfg every build starts from.
iap2_base() {
    if [ -f "$STATE/iap2-original-missing" ] || [ -f "$STATE/iap2-original-empty" ]; then echo "$IAP2_ETC"
    else echo "$IAP2.bak"
    fi
}

restore_runhmi_bak() {
    _stock_runhmi "$RUN_HMI.bak" && atomic_copy "$RUN_HMI.bak" "$RUN_HMI" && _stock_runhmi "$RUN_HMI"
}

restore_iap2_bak() {
    _stock_iap2 "$IAP2.bak" && atomic_copy "$IAP2.bak" "$IAP2" && _stock_iap2 "$IAP2"
}

restore_iap2_state() {
    if [ "$IAP2_WAS_FILE" = no ]; then rm -f "$IAP2"; return; fi
    if [ "$IAP2_WAS_EMPTY" = yes ]; then rm -f "$IAP2" && touch "$IAP2"; return; fi
    if [ -f "$STATE/iap2-original-missing" ]; then rm -f "$IAP2"; return; fi
    if [ -f "$STATE/iap2-original-empty" ]; then rm -f "$IAP2" && touch "$IAP2"; return; fi
    restore_iap2_bak
}

backup_system() {
    mkdir -p "$STATE/.tmp" 2>/dev/null || return 1
    for _s in $SYSTEM_FILES; do
        rm -f "$STATE/.tmp/system.$_s"
        if [ -f "$SYSTEM_SCRIPTS/$_s" ]; then atomic_copy "$SYSTEM_SCRIPTS/$_s" "$STATE/.tmp/system.$_s" || return 1; fi
    done
    if [ -f "$SYSTEM_ESD" ]; then atomic_copy "$SYSTEM_ESD" "$STATE/.tmp/system.esd" || return 1; else rm -f "$STATE/.tmp/system.esd"; fi
}

restore_system() {
    for _s in $SYSTEM_FILES; do
        if [ -f "$STATE/.tmp/system.$_s" ]; then atomic_copy "$STATE/.tmp/system.$_s" "$SYSTEM_SCRIPTS/$_s" || return 1
        else rm -f "$SYSTEM_SCRIPTS/$_s" || return 1; fi
    done
    if [ -f "$STATE/.tmp/system.esd" ]; then atomic_copy "$STATE/.tmp/system.esd" "$SYSTEM_ESD" || return 1; else rm -f "$SYSTEM_ESD" || return 1; fi
}

remove_old_menu_files() {
    for _f in carplay-vc.esd scripts/cpvc_activate.sh scripts/cpvc_activate_debug.sh scripts/cpvc_common.sh scripts/cpvc_copy_logs.sh scripts/cpvc_deactivate.sh scripts/cpvc_status.sh; do rm -f "$SYSTEM_BASE/$_f" || return 1; done
}

install_system() {
    for _s in $SYSTEM_FILES; do atomic_copy "$SD_SCRIPTS/$_s" "$SYSTEM_SCRIPTS/$_s" || return 1; done
    for _s in $SYSTEM_FILES; do chmod 755 "$SYSTEM_SCRIPTS/$_s" 2>/dev/null || return 1; done
    atomic_copy "$SD_ESD" "$SYSTEM_ESD"
}

clear_system_backup() {
    for _s in $SYSTEM_FILES; do rm -f "$STATE/.tmp/system.$_s"; done
    rm -f "$STATE/.tmp/system.esd"
}

remove_payload() {
    for _f in $PAYLOAD_FILES; do rm -f "$_f" 2>/dev/null || return 1; done
}

remove_markers() {
    _rc=0
    for _m in $MARKERS; do rm -f "$STATE/$_m" || _rc=1; done
    return $_rc
}

patch_present() {
    for _m in $OWNER_MARKERS; do [ -f "$STATE/$_m" ] && return 0; done
    [ "$(_bridge_count "$RUN_HMI")" != 0 ] || [ "$(_cover_count "$RUN_HMI")" != 0 ] ||
        _own_wrapper "$MMIPOD" || [ -f "$TEL_DEST" ] || [ -d "$UPD" ] || [ -f "$JAR_DEST" ] || [ -f "$COVER_DEST" ] || _iap2_patched "$IAP2"
}

iap2_owned() {
    [ -f "$STATE/iap2-original-missing" ] || [ -f "$STATE/iap2-original-empty" ] ||
        { { [ -f "$STATE/active" ] || [ -s "$STATE/cpvc-variant" ]; } &&
            [ -s "$IAP2.bak" ] && _valid_iap2 "$IAP2.bak"; }
}

patch_owned() {
    [ -f "$STATE/active" ] && [ -f "$STATE/cpvc-variant" ] || return 1
    awk '/^v2\/(eu|na|cn)$/{ok=1} END{exit ok?0:1}' "$STATE/cpvc-variant" 2>/dev/null || return 1
    _stock_runhmi "$RUN_HMI.bak" || return 1
    if [ ! -f "$STATE/iap2-original-missing" ] && [ ! -f "$STATE/iap2-original-empty" ]; then
        _stock_iap2 "$IAP2.bak" || return 1
    fi
}

recovery_backups_ok() {
    ! _iap2_patched "$IAP2" || _stock_iap2 "$IAP2.bak"
}

# ---- update: every file that can change, in the order of the switch; the way back runs the other way round ----
UPD_ORDER="tel orig cover jar cpvc_lib.sh cpvc_install.sh cpvc_install_debug.sh cpvc_uninstall.sh cpvc_state.sh cpvc_logs.sh cpvc_check.sh cpvc_update.sh cpvc_apply.sh esd unit iap2 hook"
UPD_BACK="hook iap2 unit esd cpvc_apply.sh cpvc_update.sh cpvc_check.sh cpvc_logs.sh cpvc_state.sh cpvc_uninstall.sh cpvc_install_debug.sh cpvc_install.sh cpvc_lib.sh jar cover orig tel"

upd_target() {
    T_MODE=755 T_SRC= T_DEST=
    case "$1" in
        tel) T_SRC="$PAYLOAD/$TEL_NAME" T_DEST="$TEL_DEST" ;;
        orig) T_SRC="$MMIPOD" T_DEST="$MM_ORIG" ;;
        cover) T_SRC="$PAYLOAD/$COVER_NAME" T_DEST="$COVER_DEST" ;;
        jar) T_SRC="$PAYLOAD/cpvc-bridge-$JAR_KIND.jar" T_DEST="$JAR_DEST" ;;
        esd) T_SRC="$SD_ESD" T_DEST="$SYSTEM_ESD" T_MODE= ;;
        unit) T_SRC="$STATE/.tmp/unit" T_DEST="$UNIT" T_MODE= ;;
        iap2) T_SRC="$STATE/.tmp/iap2.new" T_DEST="$IAP2" T_MODE= ;;
        hook) T_SRC="$PAYLOAD/$HOOK_NAME" T_DEST="$MMIPOD" ;;
        cpvc_*.sh) T_SRC="$SD_SCRIPTS/$1" T_DEST="$SYSTEM_SCRIPTS/$1" ;;
        *) return 1 ;;
    esac
}

clear_staged() {
    for _n in $UPD_ORDER; do upd_target "$_n" && rm -f "$T_DEST.cpvc-new"; done
    rm -f "$INSTALLED.cpvc-new" "$JOURNAL.cpvc-new" "$STATE/.tmp/unit" "$STATE/.tmp/iap2.new"
    rm -f "$RUN_HMI_TMP" "$RUN_HMI_TMP.clean" "$RUN_HMI.bak.cpvc-new" "$IAP2.bak.cpvc-new"
}

write_journal() {
    {
        echo "state $1"
        echo "from $UPD_FROM"
        echo "to $CPVC_RELEASE"
        echo "changed $UPD_CHANGED"
        echo "absent $UPD_ABSENT"
        echo "end 1"
    } > "$JOURNAL.cpvc-new" 2>/dev/null
    grep -q '^end 1$' "$JOURNAL.cpvc-new" 2>/dev/null && mv "$JOURNAL.cpvc-new" "$JOURNAL" 2>/dev/null
}

# Puts the saved version back. Each step can run again after another power loss. Fails before the first change when a
# saved file is missing.
undo_update() {
    [ -f "$JOURNAL" ] || return 0
    if [ "$(get_line "$JOURNAL" state)" != ready ]; then
        _ch=" $(get_line "$JOURNAL" changed) " _ab=" $(get_line "$JOURNAL" absent) "
        grep -q '^end 1$' "$JOURNAL" 2>/dev/null && [ -s "$UPD/prev/installed" ] || return 1
        for _n in $UPD_BACK; do
            case "$_ch" in *" $_n "*) ;; *) continue ;; esac
            case "$_ab" in *" $_n "*) continue ;; esac
            [ -s "$UPD/prev/$_n" ] || return 1
        done
        _ur=0
        for _n in $UPD_BACK; do
            case "$_ch" in *" $_n "*) ;; *) continue ;; esac
            upd_target "$_n"
            case "$_ab" in *" $_n "*) rm -f "$T_DEST" || _ur=1; continue ;; esac
            if [ -n "$T_MODE" ]; then _put=atomic_program; else _put=atomic_copy; fi
            _same_file "$UPD/prev/$_n" "$T_DEST" || $_put "$UPD/prev/$_n" "$T_DEST" || { _ur=1; [ "$_n" = hook ] && return 1; }
            [ -z "$T_MODE" ] || chmod "$T_MODE" "$T_DEST" 2>/dev/null || _ur=1
        done
        atomic_copy "$UPD/prev/installed" "$INSTALLED" || _ur=1
        [ "$_ur" = 0 ] || return 1
        sync 2>/dev/null
    fi
    clear_staged
    rm -f "$JOURNAL" || return 1
    sync 2>/dev/null
    rm -rf "$UPD/prev" "$UPD/run"
    return 0
}
