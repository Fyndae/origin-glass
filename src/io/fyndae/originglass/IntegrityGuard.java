/*
 * OriginGlass — Liquid Optics Engine for OriginOS 7
 * Runtime APK Signature, Package Identity, Debugger & Anti-Tamper Guard
 * Author: Rakibul Islam Rifat / Black Rose (Fyndae)
 * Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.
 * Upstream base: FucSuperX by LuZe0y (GPL-3.0)
 */
package io.fyndae.originglass;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.InstallSourceInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;
import android.os.Debug;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Verifies APK signing certificate SHA-256, package identity, release debuggable flag,
 * ptrace/debugger attachment, installer patchers, and instrumentation hooks.
 * Strictly avoids UI/graphics imports so it stays safe in early module init.
 */
final class IntegrityGuard {
    private static final String TAG = "OriginGlass";

    enum Status {
        OK,
        SIGNATURE_MISMATCH,
        PACKAGE_RENAMED,
        DEBUGGER_ATTACHED,
        HOOK_TAMPER_DETECTED,
        PATCHER_INSTALLER
    }

    static final class Report {
        final Status status;
        final String actualSha256;
        final String installerPkg;

        Report(Status status, String actualSha256, String installerPkg) {
            this.status = status;
            this.actualSha256 = actualSha256 != null ? actualSha256 : "";
            this.installerPkg = installerPkg != null ? installerPkg : "";
        }

        boolean isUntampered() {
            return status == Status.OK;
        }
    }

    private static volatile Report sCached;

    private IntegrityGuard() {}

    static boolean isUntampered(Context ctx) {
        return verify(ctx).isUntampered();
    }

    /** Early module-load check before Context exists (safe in any Xposed process). */
    static boolean verifyModuleSelf() {
        try {
            if (hasSuspiciousInstrumentation(false)) {
                Log.e(TAG, "Integrity check failed: instrumentation detected");
                return false;
            }
            File apk = resolveModuleApk();
            if (apk != null) {
                String path = apk.getAbsolutePath();
                String expectedPkg = StrVault.s(StrVault.PKG_SELF);
                if (!path.contains(expectedPkg)) {
                    Log.e(TAG, "Integrity check failed: repackaged module path");
                    return false;
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    static Report verify(Context ctx) {
        Report cur = sCached;
        if (cur != null) return cur;

        if (ctx == null) {
            if (!verifyModuleSelf()) {
                return new Report(Status.HOOK_TAMPER_DETECTED, "", "");
            }
            return new Report(Status.OK, "", "");
        }

        synchronized (IntegrityGuard.class) {
            if (sCached != null) return sCached;
            Report r = computeReport(ctx);
            if (!r.actualSha256.isEmpty() || r.status != Status.OK) {
                sCached = r;
            }
            if (!r.isUntampered()) {
                Log.e(TAG, "OriginGlass integrity alert: " + r.status);
            }
            return r;
        }
    }

    @SuppressWarnings("deprecation")
    private static Report computeReport(Context ctx) {
        final String expectedPkg = StrVault.s(StrVault.PKG_SELF);
        final String hostPkg = ctx.getPackageName();
        final boolean inOwnProcess = expectedPkg.equals(hostPkg);

        // 1. Detect renamed/cloned repackage when running as our own SettingsActivity
        if (!inOwnProcess && ctx.getClass().getName().startsWith(expectedPkg)) {
            return new Report(Status.PACKAGE_RENAMED, "", "");
        }

        // 2. Debugger / ptrace check in own release process
        if (inOwnProcess) {
            ApplicationInfo ai = ctx.getApplicationInfo();
            boolean debuggable = ai != null && (ai.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
            if (debuggable || Debug.isDebuggerConnected() || Debug.waitingForDebugger() || isTraced()) {
                return new Report(Status.DEBUGGER_ATTACHED, "", "");
            }
        }

        // 3. Instrumentation check (Frida / Substrate / self-hooking)
        if (hasSuspiciousInstrumentation(inOwnProcess)) {
            return new Report(Status.HOOK_TAMPER_DETECTED, "", "");
        }

        // 4. Patcher installer check + APK signing certificate SHA-256 check
        PackageManager pm = ctx.getPackageManager();
        String installer = resolveInstaller(pm, expectedPkg);
        if (isKnownPatcher(installer)) {
            return new Report(Status.PATCHER_INSTALLER, "", installer);
        }

        PackageInfo pi = null;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pi = pm.getPackageInfo(expectedPkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES));
            } else {
                pi = pm.getPackageInfo(expectedPkg, PackageManager.GET_SIGNING_CERTIFICATES);
            }
        } catch (Throwable ignored) {
        }

        if (pi == null) {
            File apk = resolveModuleApk();
            if (apk != null && apk.isFile()) {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pi = pm.getPackageArchiveInfo(apk.getAbsolutePath(),
                                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES));
                    } else {
                        pi = pm.getPackageArchiveInfo(apk.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        if (pi == null) {
            return new Report(Status.OK, "", installer);
        }

        String actualSha = extractSha256(pi);
        String expectedSha = StrVault.s(StrVault.EXPECTED_SIG);
        if (!actualSha.isEmpty() && !constantTimeEquals(actualSha, expectedSha)) {
            return new Report(Status.SIGNATURE_MISMATCH, actualSha, installer);
        }

        return new Report(Status.OK, actualSha, installer);
    }

    private static String extractSha256(PackageInfo pi) {
        try {
            SigningInfo si = pi.signingInfo;
            if (si == null) return "";
            Signature[] sigs = si.hasMultipleSigners()
                    ? si.getApkContentsSigners()
                    : si.getSigningCertificateHistory();
            if (sigs == null || sigs.length == 0 || sigs[0] == null) return "";
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(sigs[0].toByteArray());
            char[] hex = new char[digest.length * 2];
            final char[] digits = "0123456789abcdef".toCharArray();
            for (int i = 0; i < digest.length; i++) {
                int v = digest[i] & 0xFF;
                hex[i * 2] = digits[v >>> 4];
                hex[i * 2 + 1] = digits[v & 0x0F];
            }
            return new String(hex);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null || a.length() != b.length()) return false;
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= (Character.toLowerCase(a.charAt(i)) ^ Character.toLowerCase(b.charAt(i)));
        }
        return diff == 0;
    }

    private static String resolveInstaller(PackageManager pm, String pkg) {
        try {
            InstallSourceInfo info = pm.getInstallSourceInfo(pkg);
            String src = info.getInstallingPackageName();
            if (src == null || src.isEmpty()) src = info.getInitiatingPackageName();
            return src != null ? src : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean isKnownPatcher(String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        String low = pkg.toLowerCase(Locale.US);
        return low.startsWith(StrVault.s(StrVault.PATCHER_1))
                || low.startsWith(StrVault.s(StrVault.PATCHER_2))
                || low.startsWith(StrVault.s(StrVault.PATCHER_3))
                || low.startsWith(StrVault.s(StrVault.PATCHER_4));
    }

    private static boolean isTraced() {
        try (BufferedReader br = new BufferedReader(new FileReader(StrVault.s(StrVault.PROC_STATUS)))) {
            String prefix = StrVault.s(StrVault.TRACER_PID);
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith(prefix)) {
                    String pid = line.substring(prefix.length()).trim();
                    return !"0".equals(pid) && !pid.isEmpty();
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean hasSuspiciousInstrumentation(boolean inOwnProcess) {
        try {
            String sub = StrVault.s(StrVault.HOOK_SUBSTRATE);
            String frida = StrVault.s(StrVault.HOOK_FRIDA);
            String lsp = StrVault.s(StrVault.HOOK_LSP);
            String ed = StrVault.s(StrVault.HOOK_ED);
            String xp = StrVault.s(StrVault.HOOK_XPOSED);
            String selfName = IntegrityGuard.class.getName();
            StackTraceElement[] stack = Thread.currentThread().getStackTrace();
            int selfFrames = 0;
            for (StackTraceElement el : stack) {
                String cn = el.getClassName();
                if (cn.contains(sub) || cn.contains(frida)) return true;
                if (selfName.equals(cn)) selfFrames++;
                if (inOwnProcess && selfFrames > 0
                        && (cn.contains(lsp) || cn.contains(ed) || cn.startsWith(xp))) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static File resolveModuleApk() {
        try {
            CodeSource cs = ModuleEntry.class.getProtectionDomain().getCodeSource();
            if (cs != null && cs.getLocation() != null) {
                File f = new File(cs.getLocation().toURI());
                if (f.isFile()) return f;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
