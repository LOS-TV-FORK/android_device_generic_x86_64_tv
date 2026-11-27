package org.los.tv.fwtool;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URL;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Client for the firmware store repo (LOS-TV-FORK/x86_64_tv-fwstore):
 * manifest.json + firmware files on raw.githubusercontent.com.
 */
final class FwStore {
    private FwStore() {}

    static final String MANIFEST_URL =
        "https://raw.githubusercontent.com/LOS-TV-FORK/x86_64_tv-fwstore/main/manifest.json";

    static final class Variant {
        String tag;
        String suffix;   // "" (plain .bin) or ".zst"
        String sha256;
        long size;
        String url;
        String targetPath() { return url; }
        String diskName(String base) { return base + suffix; }
        @Override public String toString() { return tag + (suffix.isEmpty() ? "" : suffix); }
    }

    static final class FwFile {
        String base;                      // e.g. rtw88/rtw8821c_fw.bin
        String role;                      // "wifi" | "bt" | "" (v1 manifests)
        String label;                     // human chip name, "" absent
        List<String> aliases = new ArrayList<>(); // marketing names (RTL8811CU…)
        List<String> drivers = new ArrayList<>(); // kernel driver tokens
        List<String> vendors = new ArrayList<>(); // USB vendor IDs, "" = any
        JSONArray devices = new JSONArray();
        List<Variant> variants = new ArrayList<>();
        String lastSegment() {
            int i = base.lastIndexOf('/');
            return i < 0 ? base : base.substring(i + 1);
        }
        String fwDir() {
            int i = base.indexOf('/');
            return i < 0 ? "" : base.substring(0, i);
        }
        /** Human title: label when present, else the raw basename. */
        String displayName() {
            return label != null && !label.isEmpty() ? label : lastSegment();
        }
        boolean matchesName(String s) {
            if (s == null || s.isEmpty()) return false;
            String low = s.toLowerCase();
            if (base.toLowerCase().contains(low)) return true;
            if (label != null && label.toLowerCase().contains(low)) return true;
            for (String a : aliases) if (a.toLowerCase().contains(low)) return true;
            for (String d : drivers) if (d.toLowerCase().contains(low)) return true;
            return false;
        }
    }

    /** Moves "wifi"-role files before "bt" ones, ties alphabetical. */
    static void sortFiles(List<FwFile> files) {
        files.sort((a, b) -> {
            int ra = "bt".equals(a.role) ? 1 : 0, rb = "bt".equals(b.role) ? 1 : 0;
            if (ra != rb) return ra - rb;
            return a.base.compareTo(b.base);
        });
    }

    /** Vendor group by file path, for the catalog filter.
     *  Keys: rtl | intel | qca | mtk | brcm | other. */
    static String vendorOf(String base) {
        String b = base == null ? "" : base.toLowerCase();
        if (b.startsWith("rtlwifi/") || b.startsWith("rtl_bt/") || b.startsWith("rtl_")
                || b.startsWith("rtw88/") || b.startsWith("rtw89/") || b.startsWith("rtl8")
                || b.startsWith("rtw_")) {
            return "rtl";
        }
        if (b.startsWith("iwlwifi-") || b.startsWith("intel/")) return "intel";
        if (b.startsWith("ath") || b.startsWith("qca") || b.startsWith("wcn")
                || b.startsWith("wil6210") || b.startsWith("htc_") || b.startsWith("ar9271")
                || b.startsWith("carl9170")) {
            return "qca";
        }
        if (b.startsWith("mt7") || b.startsWith("mt8") || b.startsWith("mediatek/")) return "mtk";
        if (b.startsWith("brcm") || b.startsWith("cyw") || b.startsWith("cypress/")
                || b.startsWith("bcm43")) {
            return "brcm";
        }
        return "other";
    }

    interface Listener { void onLine(String s); }

    /** Fetches the manifest with a cache: %1$s file in app cache dir. */
    static List<FwFile> fetchManifest(Listener log, android.content.Context ctx) throws Exception {
        File cache = null;
        if (ctx != null) {
            cache = new File(ctx.getCacheDir(), "manifest.json");
            long age = System.currentTimeMillis() - cache.lastModified();
            if (cache.exists() && age >= 0 && age < 5 * 60 * 1000L) {
                try (FileInputStream in = new FileInputStream(cache)) {
                    byte[] b = readAll(in);
                    List<FwFile> files = parseManifest(new String(b, StandardCharsets.UTF_8));
                    if (log != null) log.onLine("manifest (cache): " + files.size() + " files");
                    return files;
                } catch (Exception ignored) {
                }
            }
        }
        String body = httpGet(MANIFEST_URL, null);
        if (cache != null) {
            try (java.io.FileOutputStream os = new java.io.FileOutputStream(cache)) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
        }
        List<FwFile> files = parseManifest(body);
        if (log != null) log.onLine("manifest: " + files.size() + " files");
        return files;
    }

    private static byte[] readAll(InputStream in) throws Exception {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        return bos.toByteArray();
    }

    private static List<FwFile> parseManifest(String body) throws Exception {
        JSONObject root = new JSONObject(body);
        List<FwFile> files = new ArrayList<>();
        JSONArray arr = root.getJSONArray("files");
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            FwFile f = new FwFile();
            f.base = o.getString("path");
            f.role = o.optString("role", "");
            f.label = o.optString("label", "");
            JSONArray al = o.optJSONArray("aliases");
            if (al != null) {
                for (int j = 0; j < al.length(); j++) {
                    String a = al.optString(j);
                    if (!a.isEmpty()) f.aliases.add(a);
                }
            }
            JSONArray dl = o.optJSONArray("drivers");
            if (dl != null) {
                for (int j = 0; j < dl.length(); j++) {
                    String d = dl.optString(j);
                    if (!d.isEmpty()) f.drivers.add(d);
                }
            }
            JSONArray vl = o.optJSONArray("vendors");
            if (vl != null) {
                for (int j = 0; j < vl.length(); j++) {
                    String v = vl.optString(j);
                    if (!v.isEmpty()) f.vendors.add(v);
                }
            }
            f.devices = o.optJSONArray("devices");
            JSONArray vv = o.optJSONArray("variants");
            if (vv == null) continue;
            for (int j = 0; j < vv.length(); j++) {
                JSONObject v = vv.getJSONObject(j);
                Variant var = new Variant();
                var.tag = v.getString("tag");
                var.suffix = v.optString("suffix", "");
                var.sha256 = v.getString("sha256");
                var.size = v.optLong("size", -1);
                var.url = v.getString("url");
                f.variants.add(var);
            }
            files.add(f);
        }
        return files;
    }

    /** Streams a firmware variant to disk, verifying size + sha256. */
    static void download(Variant v, File dst, Listener log) throws Exception {
        File tmp = new File(dst.getAbsolutePath() + ".tmp");
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        InputStream in = httpGetStream(v.url);
        long total = 0;
        try (java.io.OutputStream os = new java.io.FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                md.update(buf, 0, n);
                total += n;
                if (log != null && (total / (1024 * 1024)) % 4 == 0) {
                    log.onLine("PROGRESS|" + (total / 1024) + " KiB");
                }
            }
            os.flush();
        }
        in.close();
        if (v.size >= 0 && total != v.size) {
            tmp.delete();
            throw new IllegalStateException("size mismatch: got " + total + " want " + v.size);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : md.digest()) sb.append(String.format("%02x", b));
        String got = sb.toString();
        String want = v.sha256.toLowerCase();
        if (!got.equals(want)) {
            tmp.delete();
            throw new IllegalStateException("sha256 mismatch: got " + got + " want " + want);
        }
        Applier.unmountStack(dst.getAbsolutePath());
        dst.delete();
        if (!tmp.renameTo(dst)) throw new IllegalStateException("rename failed");
        if (log != null) log.onLine("sha256 ok: " + got.substring(0, 12) + "…");
    }

    private static InputStream httpGetStream(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setConnectTimeout(15000);
        c.setReadTimeout(60000);
        if (c.getResponseCode() >= 300 || c.getResponseCode() < 200) {
            throw new IllegalStateException("HTTP " + c.getResponseCode() + " " + url);
        }
        return c.getInputStream();
    }

    private static String httpGet(String url, Listener log) throws Exception {
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        InputStream in = httpGetStream(url);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }
}
