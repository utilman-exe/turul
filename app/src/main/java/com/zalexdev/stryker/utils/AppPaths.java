package com.zalexdev.stryker.utils;

import com.stryker.terminal.bridge.StrykerLog;

import com.zalexdev.stryker.BuildConfig;

/**
 * Package name and on-device paths, derived from the build's applicationId so that
 * variants with a suffix (e.g. the ".dev" debug build) use their own data directory.
 */
public final class AppPaths {
    /** Installed package name, e.g. "com.zalexdev.stryker" or "com.zalexdev.stryker.dev". */
    public static final String PKG = BuildConfig.APPLICATION_ID;
    /** Package name used by the asset scripts as shipped, rewritten to {@link #PKG} on extraction. */
    public static final String ASSET_PKG = "com.zalexdev.stryker";
    /** App files directory, without a trailing slash. */
    public static final String FILES = "/data/data/" + PKG + "/files";

    /** Extracted asset scripts that hardcode the package name. */
    private static final String[] PKG_SCRIPTS = {"bootroot_env", "stryker"};

    private AppPaths() {
    }

    /**
     * Rewrites the shipped package name inside an extracted asset script so it points at
     * this build's data directory. No-op for the release package or for other files.
     */
    public static void fixExtractedScript(java.io.File file) {
        if (PKG.equals(ASSET_PKG)) return;
        boolean match = false;
        for (String name : PKG_SCRIPTS) match |= name.equals(file.getName());
        if (!match) return;
        try {
            java.nio.charset.Charset utf8 = java.nio.charset.Charset.forName("UTF-8");
            byte[] raw = new byte[(int) file.length()];
            try (java.io.FileInputStream in = new java.io.FileInputStream(file)) {
                int off = 0;
                while (off < raw.length) {
                    int n = in.read(raw, off, raw.length - off);
                    if (n < 0) break;
                    off += n;
                }
            }
            String text = new String(raw, utf8);
            String fixed = text.replace("/data/data/" + ASSET_PKG + "/", "/data/data/" + PKG + "/")
                    .replace("=" + ASSET_PKG + "\n", "=" + PKG + "\n");
            if (fixed.equals(text)) return;
            try (java.io.FileOutputStream out = new java.io.FileOutputStream(file)) {
                out.write(fixed.getBytes(utf8));
            }
        } catch (java.io.IOException e) {
            StrykerLog.e("AppPaths", "Failed to rewrite package in " + file, e);
        }
    }
}
