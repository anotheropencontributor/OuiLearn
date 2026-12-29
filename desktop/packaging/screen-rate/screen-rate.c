/*
 * Copyright (C) 2026 Adil Amarsi
 * SPDX-License-Identifier: GPL-3.0-only
 *
 * This file is part of OuiLearn, free software under the GNU General Public License version 3,
 * with no warranty (see LICENSE). Keep this notice in every copy (GPL section 7(b)).
 *
 * Text and data mining rights are reserved under Article 4(3) of EU Directive 2019/790, except as
 * the GPL allows.
 */

#define _GNU_SOURCE
#include <dlfcn.h>
#include <stddef.h>

/*
 * Tells Skiko the rate of a Linux screen, as the library it asks for by the name libXrandr.so. It takes
 * the functions below from there (xrandr_utils.cc), and works out the rate of the last screen that
 * is on. While none is, or when a virtual one has no rate, it gets 0 and never draws again. So these
 * answer in place of the system's own: with one screen, the fastest of those that are on, or with
 * nothing, for which Skiko takes 60 Hz.
 *
 * Skiko calls them from one thread. The types are the parts of Xrandr.h that it reads. Only the crtcs and
 * the modes are filled in: SkiaLayer.currentDPI also reads the outputs and would crash, and nothing here
 * asks for it. After an update of Skiko, look at display.cc again.
 */

typedef unsigned long XID;

typedef struct {
    XID id;
    unsigned int width, height;
    unsigned long dotClock;
    unsigned int hSyncStart, hSyncEnd, hTotal, hSkew, vSyncStart, vSyncEnd, vTotal;
    char *name;
    unsigned int nameLength;
    unsigned long modeFlags;
} Mode;

typedef struct {
    unsigned long timestamp, configTimestamp;
    int ncrtc;
    XID *crtcs;
    int noutput;
    XID *outputs;
    int nmode;
    Mode *modes;
} Resources;

typedef struct {
    unsigned long timestamp;
    int x, y;
    unsigned int width, height;
    XID mode;
    unsigned short rotation;
    int noutput;
    XID *outputs;
    unsigned short rotations;
    int npossible;
    XID *possible;
} Crtc;

static Mode mode;
static XID crtcId = 1;
static Crtc crtc;
static Resources resources;

/* Beyond these a rate is made up. */
static const double SLOWEST = 20, FASTEST = 1000;

/* An interlaced screen shows half the lines at a time, and one that doubles them shows each twice. Skiko knows of neither. */
enum { INTERLACED = 0x10, DOUBLED = 0x20 };

static double rate(const Mode *of) {
    double dots = (double) of->hTotal * of->vTotal;
    double hertz = dots > 0 ? of->dotClock / dots : 0;
    return hertz >= SLOWEST && hertz <= FASTEST ? hertz : 0;
}

Resources *XRRGetScreenResourcesCurrent(void *display, XID window) {
    Resources *(*get)(void *, XID) = dlsym(RTLD_NEXT, "XRRGetScreenResourcesCurrent");
    Crtc *(*getCrtc)(void *, Resources *, XID) = dlsym(RTLD_NEXT, "XRRGetCrtcInfo");
    void (*freeCrtc)(Crtc *) = dlsym(RTLD_NEXT, "XRRFreeCrtcInfo");
    void (*freeAll)(Resources *) = dlsym(RTLD_NEXT, "XRRFreeScreenResources");
    if (!get || !getCrtc || !freeCrtc || !freeAll) return NULL;
    Resources *all = get(display, window);
    if (!all) return NULL;
    double fastest = 0;
    for (int i = 0; i < all->ncrtc; i++) {
        /* Nothing comes back for a screen that was unplugged just now. */
        Crtc *one = getCrtc(display, all, all->crtcs[i]);
        if (!one) continue;
        for (int j = 0; j < all->nmode; j++) {
            if (all->modes[j].id != one->mode) continue;
            Mode now = all->modes[j];
            if (now.modeFlags & INTERLACED) now.dotClock *= 2;
            if (now.modeFlags & DOUBLED) now.dotClock /= 2;
            if (rate(&now) > fastest) {
                mode = now;
                fastest = rate(&now);
            }
        }
        freeCrtc(one);
    }
    freeAll(all);
    if (fastest == 0) return NULL;
    mode.name = NULL;
    mode.nameLength = 0;
    crtc.mode = mode.id;
    resources.ncrtc = 1;
    resources.crtcs = &crtcId;
    resources.nmode = 1;
    resources.modes = &mode;
    return &resources;
}

Crtc *XRRGetCrtcInfo(void *display, Resources *of, XID id) {
    return &crtc;
}

void XRRFreeCrtcInfo(Crtc *info) {}

void XRRFreeScreenResources(Resources *of) {}
