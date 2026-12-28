/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
/* Phone library, preloaded into the stock mm-ipod. Asks the iPhone for its call list, sends hold, resume, mute and dial
 * to it and gives the clock of the unit to the Java part. Both sides talk through small files in RAM (M_DIR). The
 * offsets below belong to exactly one driver version, the installer checks its size before. */
#define _QNX_SOURCE
#include <dlfcn.h>
#include <stdint.h>
#include <string.h>
#include <stdio.h>
#include <stdarg.h>
#include <stdlib.h>
#include <unistd.h>
#include <fcntl.h>
#include <pthread.h>
#include <time.h>
#include <sys/stat.h>

/* Telephone state lives in RAM (empty after every boot). */
#define M_DIR       "/ramdisk/carplayvc"
#define M_HOLD      "/ramdisk/carplayvc/tel-hold"
#define M_MUTE      "/ramdisk/carplayvc/tel-mute"
#define M_RECENTS   "/ramdisk/carplayvc/tel-recents"
#define M_RECENTS_T "/ramdisk/carplayvc/tel-recents.tmp"
#define M_RECENTS_R "/ramdisk/carplayvc/tel-recents-req"
#define M_TIME_REQ  "/ramdisk/carplayvc/tel-time-req"
#define M_TIME      "/ramdisk/carplayvc/tel-time"
#define M_TIME_T    "/ramdisk/carplayvc/tel-time.tmp"
#define M_DIAL      "/ramdisk/carplayvc/tel-dial"
/* Full log with the debug marker (small, kept on /tsd); without it only essential lines, in RAM. */
#define LOGFILE     "/tsd/var/carplayvc/cpvc-tel-lib.log"
#define LOG_QUIET   "/ramdisk/carplayvc/cpvc-tel-lib.log"
#define LOG_CAP_QUIET (64L * 1024L)

#define IDENT_SLOT0_FPTR_OFF  4

#define LINK_MUTEX_OFF   0x4c
#define LINK_CAP_OFF     0xa4
#define LINK_CAP_COMM    0x400u
#define LINK_FLAGS_OFF   0xfc
#define LINK_FLG_SLU     0x2u
#define LINK_RCNT_OFF    0x100
#define LINK_ROWS_OFF    0x104
#define LINK_RBUF_OFF    0x108
#define LINK_RBUFSZ_OFF  0x10c

#define ROW_SIZE         0x38
#define ROW_INDEX_OFF    0x08
#define ROW_REMOTEID_OFF 0x0c
#define ROW_DISPLAY_OFF  0x10
#define ROW_LABEL_OFF    0x14
#define ROW_SERVICE_OFF  0x1c
#define ROW_TYPE_OFF     0x20
#define ROW_TS_OFF       0x28
#define ROW_OCC_OFF      0x34
#define RECENTS_MAX      40

#define MSG_HOLD  0x415Fu
#define MSG_MUTE  0x4160u
#define MSG_DIAL  0x415Au

#define PARAM_STATUS_ID          0
#define PARAM_DIAL_TYPE_ID       0
#define PARAM_DIAL_DEST_ID       1
#define PARAM_DIAL_SERVICE_ID    2
#define PARAM_DIAL_TYPE_DEST     0
#define PARAM_DIAL_SERVICE_TEL   1

#define POLL_MS         150
#define SLU_RETRY_TICKS 13
#define STATUS_RETRY_TICKS 13
#define SLU_MAX_TRIES   12

typedef void *(*sendlist_pop_fn)(void *link);
typedef int  (*sendlist_push_fn)(void *link, void *pkt);
typedef int  (*addparam_num_fn)(void *link, void *pkt, unsigned id, const void *data, unsigned len);
typedef int  (*addparam_str_fn)(void *link, void *pkt, unsigned id, const char *str);
typedef int  (*send_message_fn)(void *link, void *pkt, unsigned msgid);
typedef int  (*ident_fn)(void *ctx, void *pkt);
typedef int  (*slu_fn)(void *link);
typedef void (*link_destroy_fn)(void *link);

static sendlist_pop_fn  g_pop  = 0;
static sendlist_push_fn g_push = 0;
static addparam_num_fn  g_addn = 0;
static addparam_str_fn  g_adds = 0;
static send_message_fn  g_send = 0;
static slu_fn           g_slu  = 0;
static ident_fn         g_ident0_orig = 0;

static volatile void *g_link = 0;
static volatile int   g_patched = 0;
static volatile int   g_thread_started = 0;
static char g_hold_tok[96] = "";
static char g_mute_tok[96] = "";
static char g_dial_tok[96] = "";
static int g_hold_retry = 0;
static int g_mute_retry = 0;

static int      g_slu_done = 0;
static int      g_slu_backoff = 0;
static unsigned g_slu_tries = 0;
static unsigned g_slu_given_up = 0;
static unsigned g_recents_token = 0;

static unsigned long hu_epoch(void)
{
    time_t now = time(0);
    return (now == (time_t)-1) ? 0UL : (unsigned long)now;
}

/* Debug marker of the menu, looked at every five seconds. */
#define CPVC_DEBUG_MARKER "/tsd/var/carplayvc/debug-enabled"
static int cpvc_debug_on(void)
{
    static time_t checked;
    static int on;
    time_t now = time(0);
    if (!checked || now < checked || now - checked >= 5) {
        on = access(CPVC_DEBUG_MARKER, F_OK) == 0;
        checked = now ? now : 1;
    }
    return on;
}

/* Without the debug marker only session start and end, the patch result and failures are written. */
static int tlog_essential(const char *fmt)
{
    return strncmp(fmt, "SESSION:", 8) == 0 || strncmp(fmt, "do_patch:", 9) == 0 ||
           strstr(fmt, "fail") != NULL || strstr(fmt, "missing") != NULL ||
           strstr(fmt, "giving up") != NULL || strstr(fmt, "give up") != NULL;
}

static void tlog(const char *fmt, ...)
{
    FILE *f;
    int debug = cpvc_debug_on();
    struct stat st;
    if (!debug) {
        if (!tlog_essential(fmt)) return;
        mkdir(M_DIR, 0755);
        if (stat(LOG_QUIET, &st) == 0 && st.st_size > LOG_CAP_QUIET) rename(LOG_QUIET, LOG_QUIET ".1");
    }
    f = fopen(debug ? LOGFILE : LOG_QUIET, "a");
    if (!f) return;
    {
        va_list ap; char buf[240];
        unsigned long ep = hu_epoch();
        va_start(ap, fmt);
        vsnprintf(buf, sizeof buf, fmt, ap);
        va_end(ap);
        if (ep == 0) fprintf(f, "[epoch-unknown] %s\n", buf);
        else         fprintf(f, "[%lu] %s\n", ep, buf);
    }
    fclose(f);
}

static unsigned link_cap(void *link)
{
    if (!link) return 0;
    return *(volatile unsigned *)((uint8_t *)link + LINK_CAP_OFF);
}

static void log_link_state(const char *tag)
{
    void *link = (void *)g_link;
    unsigned cap = link_cap(link);
    tlog("%s: communication=%d", tag,
         (cap & LINK_CAP_COMM) ? 1 : 0);
}

static void reset_recents_state(void)
{
    g_slu_done = 0;
    g_slu_backoff = 0;
    g_slu_tries = 0;
    g_slu_given_up = 0;
    g_recents_token = 0;
}

static int my_ident0(void *ctx, void *pkt)
{
    if (ctx != (void *)g_link) {
        g_link = ctx;
        reset_recents_state();
        g_hold_tok[0] = 0;
        g_mute_tok[0] = 0;
        g_hold_retry = 0;
        g_mute_retry = 0;
        tlog("SESSION: NEW LINK at epoch=%lu (telephony status resync)", hu_epoch());
    } else {
        g_link = ctx;
    }
    if (g_ident0_orig) return g_ident0_orig(ctx, pkt);
    return 0;
}

void link_destroy(void *link)
{
    static link_destroy_fn real = 0;
    if (!real) real = (link_destroy_fn)dlsym(RTLD_NEXT, "link_destroy");
    if (link && link == (void *)g_link) {
        g_link = 0;
        tlog("SESSION: CLOSING at epoch=%lu slu_tries=%u/%u slu_given_up=%u",
             hu_epoch(), g_slu_tries, (unsigned)SLU_MAX_TRIES, g_slu_given_up);
        tlog("link_destroy: active link cleared");
    } else if (link) {
        tlog("link_destroy: non-active link");
    }
    if (real) real(link);
}

/* Hold, resume and mute: one status message to the iPhone. */
static int send_call_status(void *link, unsigned msgid, unsigned char status)
{
    void *pkt;
    int rc;
    if (!g_pop || !g_push || !g_addn || !g_send || !link) return -3;
    pkt = g_pop(link);
    if (!pkt) return -2;
    rc = g_addn(link, pkt, PARAM_STATUS_ID, &status, 1);
    if (rc == 0) rc = g_send(link, pkt, msgid);
    g_push(link, pkt);
    return rc;
}

/* Asks the iPhone to call a number. */
static int send_initiate_call(void *link, const char *number)
{
    void *pkt;
    int rc;
    unsigned char type = (unsigned char)PARAM_DIAL_TYPE_DEST;
    unsigned char service = (unsigned char)PARAM_DIAL_SERVICE_TEL;
    if (!g_pop || !g_push || !g_addn || !g_adds || !g_send || !link || !number || !number[0]) return -3;
    pkt = g_pop(link);
    if (!pkt) return -2;
    rc = g_addn(link, pkt, PARAM_DIAL_TYPE_ID, &type, 1);
    if (rc == 0) rc = g_adds(link, pkt, PARAM_DIAL_DEST_ID, number);
    if (rc == 0) rc = g_addn(link, pkt, PARAM_DIAL_SERVICE_ID, &service, 1);
    if (rc == 0) rc = g_send(link, pkt, MSG_DIAL);
    g_push(link, pkt);
    return rc;
}

static int read_marker(const char *path, char *buf, int buflen)
{
    int fd = open(path, O_RDONLY);
    ssize_t n;
    if (fd < 0) { buf[0] = 0; return -1; }
    n = read(fd, buf, buflen - 1); close(fd);
    if (n <= 0) { buf[0] = 0; return -1; }
    buf[n] = 0;
    return (buf[0] == '1') ? 1 : (buf[0] == '0') ? 0 : -1;
}

static int read_raw(const char *path, char *buf, int buflen)
{
    int fd = open(path, O_RDONLY);
    ssize_t n;
    if (fd < 0) { buf[0] = 0; return -1; }
    n = read(fd, buf, buflen - 1); close(fd);
    if (n <= 0) { buf[0] = 0; return -1; }
    buf[n] = 0;
    return 0;
}

static void first_token(char *dst, int dstsz, const char *src)
{
    int i = 0;
    if (dstsz <= 0) return;
    while (src[i] && src[i] != ' ' && src[i] != '\n' && src[i] != '\r' && i + 1 < dstsz) {
        dst[i] = src[i];
        i++;
    }
    dst[i] = 0;
}

static void copy_tok(char *dst, int dstsz, const char *src)
{
    int i = 0;
    if (dstsz <= 0) return;
    if (src) {
        while (src[i] && i + 1 < dstsz) {
            dst[i] = src[i];
            i++;
        }
    }
    dst[i] = 0;
}

/* Clock of the unit for the call duration. */
static int publish_hu_time(void)
{
    time_t now = time(0);
    struct tm *lt;
    int sod;
    FILE *f;
    if (now == (time_t)-1) {
        tlog("tel-time: time() failed");
        return -1;
    }
    lt = localtime(&now);
    if (!lt) lt = gmtime(&now);
    if (!lt) {
        tlog("tel-time: localtime failed");
        return -1;
    }
    sod = lt->tm_hour * 3600 + lt->tm_min * 60 + lt->tm_sec;
    mkdir(M_DIR, 0755);
    f = fopen(M_TIME_T, "w");
    if (!f) {
        tlog("tel-time: tmp open failed");
        return -1;
    }
    fprintf(f, "%d\n", sod);
    fclose(f);
    if (rename(M_TIME_T, M_TIME) < 0) {
        tlog("tel-time: rename failed");
        return -1;
    }
    tlog("tel-time published");
    return 0;
}

static unsigned bstrlen(const char *s, unsigned limit)
{
    unsigned n = 0;
    while (n < limit && s[n]) n++;
    return n;
}

static void copy_field(char *dst, unsigned dstsz, const char *src, unsigned srclimit)
{
    unsigned n = 0;
    if (dstsz == 0) return;
    if (src) {
        unsigned lim = bstrlen(src, srclimit);
        while (n + 1 < dstsz && n < lim) {
            char c = src[n];
            dst[n] = (c == '|' || c == '\n' || c == '\r') ? ' ' : c;
            n++;
        }
    }
    dst[n] = 0;
}

static void format_timesuffix(char *dst, unsigned dstsz,
                              int day, int month, int year, int hour, int minute,
                              int today_d, int today_m, int today_y)
{
    if (dstsz == 0) return;
    dst[0] = 0;
    if (day <= 0 || month <= 0 || year <= 0) return;
    if (day == today_d && month == today_m && year == today_y) {
        snprintf(dst, dstsz, "%02d:%02d", hour, minute);
    } else {
        snprintf(dst, dstsz, "%02d:%02d / %02d.%02d.", hour, minute, day, month);
    }
}

/* Call list of the driver as text lines for the Java part. */
static void publish_recents(void *link)
{
    unsigned types[RECENTS_MAX];
    unsigned services[RECENTS_MAX];
    unsigned occs[RECENTS_MAX];
    unsigned idxs[RECENTS_MAX];
    uint64_t  tss[RECENTS_MAX];
    char nums[RECENTS_MAX][64];
    char names[RECENTS_MAX][96];
    char labels[RECENTS_MAX][64];
    unsigned cnt = 0, i;
    int valid = 0;
    int today_d = 0, today_m = 0, today_y = 0;
    {
        time_t now = time(0);
        struct tm *nlt = (now == (time_t)-1) ? 0 : localtime(&now);
        if (!nlt && now != (time_t)-1) nlt = gmtime(&now);
        if (nlt) {
            today_d = nlt->tm_mday;
            today_m = nlt->tm_mon + 1;
            today_y = nlt->tm_year + 1900;
        }
    }

    pthread_mutex_t *mtx = (pthread_mutex_t *)((uint8_t *)link + LINK_MUTEX_OFF);
    if (pthread_mutex_lock(mtx) != 0) {
        tlog("recents: mutex lock failed -> skip");
        return;
    }
    {
        unsigned short rows = *(volatile unsigned short *)((uint8_t *)link + LINK_ROWS_OFF);
        const uint8_t *buf  = *(uint8_t **)((uint8_t *)link + LINK_RBUF_OFF);
        unsigned bufsz      = *(volatile unsigned *)((uint8_t *)link + LINK_RBUFSZ_OFF);

        if (rows == 0) {
            valid = 1;
        } else if (!buf || bufsz < ROW_SIZE) {
            tlog("recents: inconsistent rows=%u bufsz=0x%x -> skip", rows, bufsz);
        } else {
            const uint8_t *row = buf;
            const uint8_t *end = buf + bufsz;
            unsigned done = 0;
            while (done < rows && cnt < RECENTS_MAX) {
                const char *rid, *dn, *lb;
                uint32_t ty, rsz;
                uint16_t idx;
                uint8_t svc, occ;
                uint64_t ts;
                memcpy(&rsz, row, sizeof rsz);
                if (rsz < ROW_SIZE || row + rsz > end) {
                    tlog("recents: row %u bad rsz=0x%x (rows=%u bufsz=0x%x) -> stop", done, rsz, rows, bufsz);
                    break;
                }
                memcpy(&idx, row + ROW_INDEX_OFF, sizeof idx);
                memcpy(&ty, row + ROW_TYPE_OFF, sizeof ty);
                memcpy(&ts, row + ROW_TS_OFF, sizeof ts);
                svc = *(const uint8_t *)(row + ROW_SERVICE_OFF);
                occ = *(const uint8_t *)(row + ROW_OCC_OFF);
                memcpy(&rid, row + ROW_REMOTEID_OFF, sizeof rid);
                memcpy(&dn, row + ROW_DISPLAY_OFF, sizeof dn);
                memcpy(&lb, row + ROW_LABEL_OFF, sizeof lb);
                if (rid < (const char *)buf || rid >= (const char *)end) rid = 0;
                if (dn  < (const char *)buf || dn  >= (const char *)end) dn  = 0;
                if (lb  < (const char *)buf || lb  >= (const char *)end) lb  = 0;
                types[cnt] = ty;
                services[cnt] = svc;
                occs[cnt] = occ ? occ : 1;
                idxs[cnt] = idx;
                tss[cnt]   = ts;
                copy_field(nums[cnt],   sizeof nums[cnt],   rid,
                           rid ? (unsigned)((const char *)end - rid) : 0);
                copy_field(names[cnt],  sizeof names[cnt],  dn,
                           dn ? (unsigned)((const char *)end - dn) : 0);
                copy_field(labels[cnt], sizeof labels[cnt], lb,
                           lb ? (unsigned)((const char *)end - lb) : 0);
                cnt++;
                done++;
                row += rsz;
            }
            if (done < rows) tlog("recents: partial walk %u/%u rows", done, rows);
            valid = 1;
        }
    }
    pthread_mutex_unlock(mtx);

    if (!valid) return;

    {
        FILE *f;
        mkdir(M_DIR, 0755);
        f = fopen(M_RECENTS_T, "w");
        if (!f) { tlog("recents: tmp open failed -> skip"); return; }
        fprintf(f, "count::%u\n", cnt);
        for (i = 0; i < cnt; i++) {
            int day = 0, month = 0, year = 0, hour = 0, minute = 0, second = 0;
            char suffix[32];
            if (tss[i] != 0ULL) {
                time_t tt = (time_t)tss[i];
                struct tm *lt = localtime(&tt);
                if (!lt) lt = gmtime(&tt);
                if (lt) {
                    day = lt->tm_mday; month = lt->tm_mon + 1; year = lt->tm_year + 1900;
                    hour = lt->tm_hour; minute = lt->tm_min; second = lt->tm_sec;
                }
            }
            format_timesuffix(suffix, sizeof suffix, day, month, year, hour, minute,
                              today_d, today_m, today_y);
            /* type|num|name|d|m|y|h|mi|s|label|service|occ|index|timesuffix */
            fprintf(f, "%u|%s|%s|%d|%d|%d|%d|%d|%d|%s|%u|%u|%u|%s\n",
                    types[i], nums[i], names[i], day, month, year, hour, minute, second,
                    labels[i], services[i], occs[i], idxs[i], suffix);
        }
        fclose(f);
    }
    if (rename(M_RECENTS_T, M_RECENTS) < 0) {
        tlog("recents: rename failed -> skip");
        return;
    }
    tlog("recents published: %u rows (counter=%u)", cnt, g_recents_token);
}

/* Asks the iPhone for its call list once the connection is ready. */
static void kick_startlistupdates(void *link)
{
    unsigned flg = *(volatile unsigned *)((uint8_t *)link + LINK_FLAGS_OFF);
    if (flg & LINK_FLG_SLU) {
        g_slu_done = 1;
        tlog("startlistupdates: already active (fc=0x%x) ours-tries=%u", flg, g_slu_tries);
        return;
    }
    if (g_slu_backoff > 0) { g_slu_backoff--; return; }
    g_slu_backoff = SLU_RETRY_TICKS;
    if (!g_slu) { tlog("startlistupdates: symbol missing -> give up"); g_slu_done = 1; return; }
    if (g_slu_tries >= (unsigned)SLU_MAX_TRIES) {
        g_slu_done = 1;
        g_slu_given_up = 1;
        tlog("startlistupdates: OURS giving up after %u/%u tries (fc=0x%x)",
             g_slu_tries, (unsigned)SLU_MAX_TRIES, flg);
        return;
    }
    g_slu_tries++;
    {
        int rc = g_slu(link);
        flg = *(volatile unsigned *)((uint8_t *)link + LINK_FLAGS_OFF);
        tlog("startlistupdates: OURS try=%u/%u rc=%d fc=0x%x",
             g_slu_tries, (unsigned)SLU_MAX_TRIES, rc, flg);
        if (rc == 0 || (flg & LINK_FLG_SLU)) g_slu_done = 1;
    }
}

/* Looks for new requests of the Java part in RAM and answers them. */
static void *watcher_thread(void *arg)
{
    char cur[96];
    char dial_num[64];
    (void)arg;
    read_marker(M_HOLD, g_hold_tok, sizeof g_hold_tok);
    read_marker(M_MUTE, g_mute_tok, sizeof g_mute_tok);
    read_raw(M_DIAL, g_dial_tok, sizeof g_dial_tok);
    tlog("watcher: alive (primed hold/mute/dial)");
    for (;;) {
        void *link = (void *)g_link;

        if (access(M_TIME_REQ, F_OK) == 0) {
            if (publish_hu_time() == 0) unlink(M_TIME_REQ);
        }

        if (link) {
            int h, m;

            h = read_marker(M_HOLD, cur, sizeof cur);
            if (h >= 0 && strcmp(cur, g_hold_tok) != 0) {
                if (g_hold_retry > 0) {
                    g_hold_retry--;
                } else {
                    int rc;
                    log_link_state("hold");
                    rc = send_call_status(link, MSG_HOLD, (unsigned char)h);
                    tlog("hold status=%d r29_rc=%d", h, rc);
                    if (rc == 0) copy_tok(g_hold_tok, sizeof g_hold_tok, cur);
                    else g_hold_retry = STATUS_RETRY_TICKS;
                }
            } else if (h >= 0) {
                g_hold_retry = 0;
            }

            m = read_marker(M_MUTE, cur, sizeof cur);
            if (m >= 0 && strcmp(cur, g_mute_tok) != 0) {
                if (g_mute_retry > 0) {
                    g_mute_retry--;
                } else {
                    int rc;
                    log_link_state("mute");
                    rc = send_call_status(link, MSG_MUTE, (unsigned char)m);
                    tlog("mute status=%d r29_rc=%d", m, rc);
                    if (rc == 0) copy_tok(g_mute_tok, sizeof g_mute_tok, cur);
                    else g_mute_retry = STATUS_RETRY_TICKS;
                }
            } else if (m >= 0) {
                g_mute_retry = 0;
            }

            if (read_raw(M_DIAL, cur, sizeof cur) == 0 && strcmp(cur, g_dial_tok) != 0) {
                int rc;
                first_token(dial_num, sizeof dial_num, cur);
                log_link_state("dial");
                rc = send_initiate_call(link, dial_num);
                tlog("dial requested number-present=%d r29_rc=%d", dial_num[0] ? 1 : 0, rc);
                if (rc == 0) copy_tok(g_dial_tok, sizeof g_dial_tok, cur);
            }

            if ((link_cap(link) & LINK_CAP_COMM) != 0) {
                unsigned token;
                int req;
                if (!g_slu_done) kick_startlistupdates(link);
                token = *(volatile unsigned *)((uint8_t *)link + LINK_RCNT_OFF);
                req = (access(M_RECENTS_R, F_OK) == 0);
                if (token != g_recents_token || req) {
                    g_recents_token = token;
                    publish_recents(link);
                    if (req) unlink(M_RECENTS_R);
                }
            }
        }
        usleep(POLL_MS * 1000);
    }
    return 0;
}

static void start_watcher_once(void)
{
    pthread_t t;
    if (g_thread_started) return;
    g_thread_started = 1;
    if (pthread_create(&t, 0, watcher_thread, 0) == 0) pthread_detach(t);
}

/* Finds the functions of the stock driver by name. Missing ones switch off only what needs them. */
static void do_patch(void)
{
    void *tbl;
    if (g_patched) return;

    g_pop  = (sendlist_pop_fn)dlsym(RTLD_DEFAULT, "packet_sendlist_pop");
    g_push = (sendlist_push_fn)dlsym(RTLD_DEFAULT, "packet_sendlist_push");
    g_addn = (addparam_num_fn)dlsym(RTLD_DEFAULT, "packet_addparam_num");
    g_adds = (addparam_str_fn)dlsym(RTLD_DEFAULT, "packet_addparam_str");
    g_send = (send_message_fn)dlsym(RTLD_DEFAULT, "link_send_message");
    g_slu  = (slu_fn)dlsym(RTLD_DEFAULT, "telephony_startlistupdates");
    tbl    = dlsym(RTLD_DEFAULT, "ident_info_funcs");

    if (!g_pop || !g_push || !g_addn || !g_send) {
        tlog("do_patch: required symbols missing -> disabled");
        return;
    }
    if (!tbl) {
        tlog("do_patch: ident_info_funcs missing -> disabled");
        return;
    }
    if (!g_adds) tlog("do_patch: packet_addparam_str missing -> dial disabled, hold/mute/time ok");
    if (!g_slu) tlog("do_patch: telephony_startlistupdates missing -> recents disabled, hold/mute ok");

    {
        volatile uint32_t *slot = (volatile uint32_t *)((uint8_t *)tbl + IDENT_SLOT0_FPTR_OFF);
        g_ident0_orig = (ident_fn)(uintptr_t)(*slot);
        *slot = (uint32_t)(uintptr_t)&my_ident0;
    }
    g_patched = 1;
    start_watcher_once();
    tlog("do_patch: armed (hold/mute/dial/time + recents, ident slot0, link_destroy)");
}

typedef void *(*dlopen_fn)(const char *, int);

/* The driver is loaded later by mm-ipod: hook in right after that. */
void *dlopen(const char *path, int flags)
{
    static dlopen_fn real = 0;
    static int in_hook = 0;
    void *h;
    if (in_hook) return 0;
    in_hook = 1;
    if (!real) {
        real = (dlopen_fn)dlsym(RTLD_NEXT, "dlopen");
        if (!real) { in_hook = 0; return 0; }
    }
    h = real(path, flags);
    if (h && !g_patched && path && strstr(path, "ipod-drvr-iap2")) {
        do_patch();
    }
    in_hook = 0;
    return h;
}

__attribute__((constructor))
static void cpvc_tel_init(void)
{
    tlog("SESSION: cpvc-tel-lib LOADED at epoch=%lu", hu_epoch());
}

__attribute__((destructor))
static void cpvc_tel_fini(void)
{
    tlog("SESSION: cpvc-tel-lib UNLOADED at epoch=%lu slu_tries=%u slu_given_up=%u",
         hu_epoch(), g_slu_tries, g_slu_given_up);
}
