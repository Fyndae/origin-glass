/*
 * OriginGlass — Liquid Optics Engine for OriginOS 7
 * Rolling-XOR Encrypted String & Constant Vault
 * Author: Rakibul Islam Rifat / Black Rose (Fyndae)
 * Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.
 * Upstream base: FucSuperX by LuZe0y (GPL-3.0)
 */
package io.fyndae.originglass;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReferenceArray;

/** Lock-free O(1) cached rolling-XOR string vault protecting sensitive constants against static string dumps. */
final class StrVault {
    static final int PKG_SELF = 0;
    static final int EXPECTED_SIG = 1;
    static final int AUTHOR_NAME = 2;
    static final int AUTHOR_SHORT = 3;
    static final int COPYRIGHT_LINE = 4;
    static final int UPSTREAM_CREDIT = 5;
    static final int PATCHER_1 = 6;
    static final int PATCHER_2 = 7;
    static final int PATCHER_3 = 8;
    static final int PATCHER_4 = 9;
    static final int HOOK_SUBSTRATE = 10;
    static final int HOOK_FRIDA = 11;
    static final int HOOK_LSP = 12;
    static final int HOOK_ED = 13;
    static final int HOOK_XPOSED = 14;
    static final int PROC_STATUS = 15;
    static final int TRACER_PID = 16;
    static final int CLS_VIVO_BLUR_RENDER = 17;
    static final int CLS_BLUR_MATERIAL = 18;
    static final int CLS_VIVO_VIEW_IMPL = 19;
    static final int FLD_OPT_KAWASE = 20;
    static final int FLD_VIB_NEAREST = 21;
    static final int FLD_VIB_TYPE = 22;
    static final int FLD_LAYERS_X = 23;
    static final int FLD_LAYERS_Y = 24;
    static final int FLD_UNDERLAY = 25;
    static final int FLD_L1_LEN_L = 26;
    static final int FLD_L1_LEN_R = 27;
    static final int MTH_NPU_ELIGIBLE = 28;
    static final int MTH_CAN_NPU = 29;

    private static final int SEED_HI = 0x5A3C;
    private static final int SEED_LO = 0x9E71;
    private static final AtomicReferenceArray<String> CACHE = new AtomicReferenceArray<>(30);
    private static final byte[][] TABLE = new byte[][]{
            new byte[]{113, 61, -3, 38, -20, 113, 4, 123, 97, 54, 86, -46, 115, -64, 1, 6, -60, -121, -127, 46, 60},
            new byte[]{-48, -35, 126, 27, 35, 25, -46, -4, -43, -23, 26, -45, 80, -106, 112, -90, -112, -33, 15, -72, 98, -121, -83, -99, -124, -26, -120, -12, 77, -78, -60, -89, 36, -71, -95, 21, -59, -72, 83, 112, -39, -70, 49, -117, -13, -119, 118, -54, -34, 59, 83, 4, -1, -49, 49, -41, -7, -82, 86, 48, -116, -111, 112, 61},
            new byte[]{-47, -18, 107, 93, 58, 36, -25, -36, 57, -46, 53, 103, -98, 111, 47, 62, -102, -3, 35, 115, 57, 86, -100, -12, 69, -28, 10, -21, 97, -20, -30, -109, -101, 27, -53, -70, 27, -33, 62, -119, 44},
            new byte[]{-57, -91, 127, 73, -36, -113, -24, 15, -45, 126, -124, 112, -56, -71, -50, -85, -104, -14, 115, -5, 74, -19, -48, 12, -123, -30, -15, -125, 91, -44, 8, -93, -5},
            new byte[]{-103, -45, -104, 37, -126, 51, 88, 94, -92, 86, -44, 27, -104, -62, -61, -36, -26, -105, -23, 119, 32, -128, 117, -11, -51, 31, 115, 76, -92, -41, 125, 31, -54, 88, -119, -53, -74, 35, 0, -87, -95, -12, -103, -116, 122, -12, -46, 70, 55},
            new byte[]{-117, -18, -51, -74, 84, -122, -5, -90, 84, -23, -61, 71, -15, 53, 9, 55, -75, -120, 76, -9, 15, 23, -67, 105, 118, 70, 75, -128, -85, 42, 17, -101, -14, -55, 110, -103, 19, 61},
            new byte[]{28, 122, -16, 25, 46, -73, 10, 8, 13, 75, 84, -8},
            new byte[]{26, 54, 38, -87, 3, -17, 22, -42, -108, 42, 3, 49, 32, -73, -114, -67, -27, -53, 120, -9, -83, -34, 114, 19, 98, 42, 18},
            new byte[]{88, 75, -103, -70, 29, 106, 62, 58, -59, 55, -106, -41, 44},
            new byte[]{-105, -39, -114, -30, 58, -87, -111, 89},
            new byte[]{32, 78, 118, 49, -70, -119, 37, -110, -74, 30, 99, 64, -6, -58, -14, 22, -77, 122, -60, 20},
            new byte[]{-113, 77, 59, 87, -1, 124, -92, 127},
            new byte[]{35, 16, -120, -39, -2, -20, 68, -113, 44},
            new byte[]{19, -70, 29, 18, -59, -41, 31, 75},
            new byte[]{-10, -20, -38, -115, -55, 88, 62, -95, -97, 74, 47, 110, -62, -88, -55, -4, 59, -74, -82, -58, -74, 119, 104, 11, -20, 94, -119, -92, -28, 64, -92, 60, -73, -90, 43},
            new byte[]{43, 30, -57, -96, -22, 38, 102, 29, -111, 74, -111, 92, 1, 23, 38, 21, -102},
            new byte[]{21, -119, -85, 15, 46, -59, 110, 32, 72, 104},
            new byte[]{-71, 13, 51, 50, -58, -120, 82, -55, 7, 34, -107, -33, 67, 110, 46, -15, 117, -78, 30, -107, -101, -42, -69, -111, 23, -68, -73, 13, 68, 29, 72, 75},
            new byte[]{55, -88, -31, -14, 114, -116, -93, -39, -123, -60, 74, -126, 17, -41, -68, 113, -120, -1, -8, 9, 76, 101, -38, -95, -110, 76, -80, -118, -81, 108},
            new byte[]{83, 27, -16, 92, -28, 16, -8, -23, -37, -12, -123, -106, -70, -30, -52, -8, -59, 10, 98, 24, 75, -81, -98, -96, -100},
            new byte[]{-30, -82, -96, 127, -42, -97, 65, -45, 75, -7, 2, 126, -89, -99, 46, 93, 86, -40, -37, -101, -63, -80, -11, 64, 45, -93, 77},
            new byte[]{-126, 16, -37, 20, 42, -75, -117, 57, -106, -41, 5, -39, -18, -104, 101, -107, -39, -12, -6},
            new byte[]{18, 12, 60, 126, -103, 61, -107, 82, -94, -5, 109, 21, 36, 82, 28, -63, 70, 7, 62},
            new byte[]{94, 32, -102, -53, 24, -74, -76, -63, 124, 32, -59, 54, 60, 107, -106, 39, -36},
            new byte[]{54, 78, -9, -28, -95, -81, 80, -2, 1, -68, -125, 46, -67, -15, 15, -1, 34},
            new byte[]{-9, 70, -66, 27, -62, -35, 75, 4, 109, -125, 35, 42, 94, -57, -89, -48, 71, 104, -45, 21, -50},
            new byte[]{82, 120, -87, -49, -78, 85, 68, 127, -28, -71, 71, -58, 17, -59},
            new byte[]{-110, -75, 107, -3, 22, -106, 38, -53, -88, 86, -4, 17, -50, -94},
            new byte[]{-21, -90, -68, -36, -32, -40, -19, -6, 32, -94, -102, 102, 117, 40, 94, -38, -31, -26, 85, 62, -72},
            new byte[]{-9, -111, -99, 104, 80, 61, -116, 69, -11, 51},
    };

    private StrVault() {}

    private static int keySeed() {
        return ((SEED_HI << 16) | (SEED_LO & 0xFFFF));
    }

    static String s(int id) {
        if (id < 0 || id >= TABLE.length) return "";
        String cached = CACHE.get(id);
        if (cached != null) return cached;
        byte[] enc = TABLE[id];
        byte[] dec = new byte[enc.length];
        int state = keySeed() ^ ((id + 1) * 0x9E3779B1);
        for (int i = 0; i < enc.length; i++) {
            state = (state * 1664525) + 1013904223;
            int mask = ((state >>> 16) ^ (state >>> 8) ^ i) & 0xFF;
            dec[i] = (byte) ((enc[i] & 0xFF) ^ mask);
        }
        String out = new String(dec, StandardCharsets.UTF_8);
        CACHE.compareAndSet(id, null, out);
        return out;
    }
}
