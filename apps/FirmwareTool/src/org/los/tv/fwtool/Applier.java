package org.los.tv.fwtool;

import java.io.File;

/**
 * Firmware swap via bind mount. Nothing touches the read-only vendor
 * partition: the downloaded file lives in /data/vendor_fw (mirroring the
 * /vendor/firmware layout) and is mounted over the real file with su.
 * Persistence across reboots is provided by the init.sh hook.
 */
final class Applier {
    private Applier() {}

    static final String MIRROR_ROOT = "/data/vendor_fw";
    private static final String VENDOR_FW = "/vendor/firmware";

    /** /data/vendor_fw/<cat>/<name where cat> from base like rtw88/rtw8821c_fw.bin */
    static String mirrorPath(FwStore.FwFile f, String suffix) {
        return MIRROR_ROOT + "/" + f.base + suffix;
    }

    static String targetPath(FwStore.FwFile f, String suffix) {
        return VENDOR_FW + "/" + f.base + suffix;
    }

    /** Active bind source for a target path, or "" if none.
     *  /proc/1/mounts = init (global) namespace: the place our binds land. */
    static String boundSource(String target) {
        Shell.Result r = Shell.su("grep ' " + target + " ' /proc/1/mounts | head -n 1");
        String line = r.ok() ? r.out.trim() : "";
        if (line.isEmpty()) return "";
        return line.split("\\s+")[0];
    }

    /** Script prologue picking a namespace enterer. Magisk su runs mounts in
     *  an isolated namespace, they vanish on su exit, so mounts go through
     *  nsenter -t 1 -m (init's namespace) when available. */
    private static String nsSetup() {
        return "NS=\"\"\n"
            + "command -v nsenter >/dev/null 2>&1 && NS=\"nsenter -t 1 -m --\"\n"
            + "[ -x /data/adb/magisk/busybox ] && NS=\"/data/adb/magisk/busybox nsenter -t 1 -m --\"\n"
            + "run() { if [ -n \"$NS\" ]; then $NS \"$@\"; else \"$@\"; fi; }\n";
    }

    /** Unmount every bind stacked on this path (repeated applies stack). */
    static void unmountStack(String path) {
        String script = nsSetup()
            + "while grep -q ' " + path + " ' /proc/1/mounts 2>/dev/null; do\n"
            + "  run umount '" + path + "' 2>/dev/null || break\n"
            + "done\n";
        Shell.su(script);
    }

    /** Apply a downloaded variant: bind mount its file over the vendor file. */
    static String apply(FwStore.FwFile file, FwStore.Variant v,
            android.content.res.Resources res) throws IllegalStateException {
        String disk = mirrorPath(file, v.suffix);
        File dstFile = new File(disk);
        if (!dstFile.isFile()) {
            throw new IllegalStateException(res.getString(R.string.applier_missing_file, disk));
        }
        String target = targetPath(file, v.suffix);
        String script =
            "set -e\n"
            + nsSetup()
            + "while grep -q ' " + target + " ' /proc/1/mounts 2>/dev/null; do\n"
            + "  run umount '" + target + "' 2>/dev/null || break\n"
            + "done\n"
            // bind mount needs the mount-point file to exist; stock image may
            // only ship the .zst version (plain name absent), make a placeholder
            + "[ -f '" + target + "' ] || ( mkdir -p \"$(dirname '" + target + "')\" && : > '" + target + "' )\n"
            + "chmod 0644 '" + disk + "'\n"
            + "chcon u:object_r:firmware_file:s0 '" + disk + "'\n"
            + "run mount -o bind '" + disk + "' '" + target + "' && echo APPLIED\n"
            + "echo \"DIAG NS=<${NS:--perso-plain-fallback}> "
            + "intns=$(grep -c vendor_fw /proc/1/mounts 2>/dev/null || echo 0) "
            + "locns=$(grep -c vendor_fw /proc/mounts 2>/dev/null || echo 0)\"";
        Shell.Result r = Shell.su(script);
        if (!r.out.contains("APPLIED")) {
            throw new IllegalStateException("mount failed: " + r.err.replaceAll("\n", " | "));
        }
        return diagOf(r.out);
    }

    /** Everything the script printed after APPLIED (NS state, mount views). */
    private static String diagOf(String out) {
        StringBuilder sb = new StringBuilder();
        boolean got = false;
        for (String line : out.split("\n")) {
            if (line.trim().equals("APPLIED")) { got = true; continue; }
            if (got && !line.isEmpty()) sb.append(line).append('\n');
        }
        return sb.toString().trim();
    }

    /** Remove the bind and the mirror copy. Returns true if unmounted. */
    static boolean rollback(FwStore.FwFile file, String suffix) {
        String target = targetPath(file, suffix);
        String disk = mirrorPath(file, suffix);
        String script =
            "set -e\n"
            + nsSetup()
            + "run umount '" + target + "' 2>/dev/null || true\n"
            + "grep -q ' " + target + " ' /proc/1/mounts || echo CLEANED\n"
            + "rm -f '" + disk + "'\n"
            + "rmdir \"$(dirname '" + disk + "')\" 2>/dev/null || true\n";
        Shell.Result r = Shell.su(script);
        return r.out.contains("CLEANED");
    }
}
