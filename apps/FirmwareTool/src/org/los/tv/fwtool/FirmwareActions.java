package org.los.tv.fwtool;

/**
 * Shared download/apply/rollback operations for both the per-device screen
 * and the catalog. All network/shell work happens on the caller thread.
 */
final class FirmwareActions {
    private FirmwareActions() {}

    /** Streams the variant into the mirror dir and bind-mounts it. */
    static void downloadAndApply(android.content.Context ctx, FwStore.FwFile f, FwStore.Variant v,
            FwStore.Listener say) throws Exception {
        android.content.res.Resources res = ctx.getResources();
        String mirror = Applier.mirrorPath(f, v.suffix);
        java.io.File dir = new java.io.File(mirror).getParentFile();
        if (dir != null && !dir.isDirectory()) {
            dir.mkdirs();
            Shell.Result r = Shell.su("mkdir -p " + dir.getAbsolutePath()
                + " && chmod 777 " + dir.getAbsolutePath());
            if (!dir.isDirectory()) {
                throw new Exception(res.getString(R.string.mkdir_failed,
                    dir.getAbsolutePath(),
                    r.err.isEmpty() ? "" : ": " + r.err.trim()));
            }
        }
        say.onLine(res.getString(R.string.download_started, v.tag));
        FwStore.download(v, new java.io.File(mirror), say);
        say.onLine("mount…");
        String diag = Applier.apply(f, v, res);
        say.onLine(res.getString(R.string.fw_applied_bind,
            diag.isEmpty() ? "" : "  [" + diag + "]"));
    }

    /** Removes active bind for any variant of the file; true if cleaned. */
    static boolean rollback(FwStore.FwFile f) {
        for (FwStore.Variant v : f.variants) {
            if (Applier.rollback(f, v.suffix)) return true;
        }
        return false;
    }
}
