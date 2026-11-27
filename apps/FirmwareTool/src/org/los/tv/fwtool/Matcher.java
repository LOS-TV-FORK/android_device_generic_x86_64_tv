package org.los.tv.fwtool;

import java.util.HashMap;
import java.util.Map;

/**
 * Shared device-to-firmware matching used by the device list, the catalog
 * and the per-device screen.
 *
 * Rules, strongest first:
 *  1. explicit USB VID:PID hints in the manifest entry;
 *  2. the device's kernel driver token listed in the manifest "drivers"
 *     array, AND (manifest "vendors" empty OR the device VID is listed)
 *     — this is how Intel/Qualcomm/MediaTek/Broadcom match without any
 *     hardcoded table;
 *  3. legacy fallback: the hardcoded Realtek rtw88/rtw89 map (works with
 *     old v1 manifests that have no drivers array).
 */
final class Matcher {
    private Matcher() {}

    // driver name -> firmware base name (wifi rtw88/rtw89 families)
    private static final Map<String, String> DRIVER_FW = new HashMap<>();
    static {
        DRIVER_FW.put("rtw_8703bu", "rtw8703b_fw.bin");
        DRIVER_FW.put("rtw_8723du", "rtw8723d_fw.bin");
        DRIVER_FW.put("rtw_8812au", "rtw8812a_fw.bin");
        DRIVER_FW.put("rtw_8814au", "rtw8814a_fw.bin");
        DRIVER_FW.put("rtw_8821cu", "rtw8821c_fw.bin");
        DRIVER_FW.put("rtw_8822bu", "rtw8822b_fw.bin");
        DRIVER_FW.put("rtw_8822cu", "rtw8822c_fw.bin");
        DRIVER_FW.put("rtw_8851bu", "rtw8851b_fw.bin");
        DRIVER_FW.put("rtw_8852au", "rtw8852a_fw.bin");
        DRIVER_FW.put("rtw_8852bu", "rtw8852b_fw.bin");
        DRIVER_FW.put("rtw_8852cu", "rtw8852c_fw.bin");
    }

    /** PCI DID[/subdev] -> iwlwifi-<fam> family. Generated from Linux 6.6
     *  pcie/drv.c + cfg/*.c (last tree where the table is still static).
     *  Key "did|fam" = wildcard DID (single family), "did:sub|fam" exact.
     *  MA/BZ/GL/SC generations resolve at runtime from hw RF id - no entry. */
    private static final String[] PCI_MAP = {
        "0082|6000g2a",
        "0083|1000",
        "0084|1000",
        "0085|6000g2a",
        "0087|6050",
        "0089|6050",
        "008a|6000g2b",
        "008b|6000g2b",
        "0090|6000g2b",
        "0091|6000g2b",
        "02f0|QuZ-a0-hr-b0",
        "06f0|QuZ-a0-hr-b0",
        "0885|6050",
        "0886|6050",
        "0887|2030",
        "0888|2030",
        "088e|6000g2b",
        "088f|6000g2b",
        "0890|2000",
        "0891|2000",
        "0892|135",
        "0893|135",
        "0894|105",
        "0895|105",
        "0896|6000g2b",
        "0897|6000g2b",
        "08ae|100",
        "08af|100",
        "08b1|7260",
        "08b2|7260",
        "08b3|3160",
        "08b4|3160",
        "095a|7265",
        "095b|7265",
        "24f3|8265",
        "24f3:0004|8000C",
        "24f3:0010|8000C",
        "24f3:0012|8000C",
        "24f3:0044|8000C",
        "24f3:0050|8000C",
        "24f3:0110|8000C",
        "24f3:0130|8000C",
        "24f3:0132|8000C",
        "24f3:0150|8000C",
        "24f3:01f0|8000C",
        "24f3:0250|8000C",
        "24f3:0810|8000C",
        "24f3:0850|8000C",
        "24f3:0910|8000C",
        "24f3:0930|8000C",
        "24f3:0950|8000C",
        "24f3:1010|8000C",
        "24f3:1012|8000C",
        "24f3:1050|8000C",
        "24f3:10b0|8000C",
        "24f3:1110|8000C",
        "24f3:1130|8000C",
        "24f3:1132|8000C",
        "24f3:1150|8000C",
        "24f3:4010|8000C",
        "24f3:8010|8000C",
        "24f3:8050|8000C",
        "24f3:8110|8000C",
        "24f3:8130|8000C",
        "24f3:8132|8000C",
        "24f3:8150|8000C",
        "24f3:9010|8000C",
        "24f3:9050|8000C",
        "24f3:9110|8000C",
        "24f3:9130|8000C",
        "24f3:9132|8000C",
        "24f3:9150|8000C",
        "24f3:b0b0|8000C",
        "24f3:c010|8000C",
        "24f3:c050|8000C",
        "24f3:c110|8000C",
        "24f3:d010|8000C",
        "24f3:d050|8000C",
        "24f3:d0b0|8000C",
        "24f4|8000C",
        "24f5|8000C",
        "24f6|8000C",
        "24fb|3168",
        "24fd|8265",
        "2526:1550|9260-th-b0-jf-b0",
        "2526:1551|9000-pu-b0-jf-b0",
        "2526:1552|9000-pu-b0-jf-b0",
        "271c|9260-th-b0-jf-b0",
        "2723|cc-a0",
        "2725:0020|ty-a0-gf-a0",
        "2725:0024|ty-a0-gf-a0",
        "2725:0090|so-a0-gf-a0",
        "2725:0310|ty-a0-gf-a0",
        "2725:0510|ty-a0-gf-a0",
        "2725:0a10|ty-a0-gf-a0",
        "2725:1673|ty-a0-gf-a0",
        "2725:1674|ty-a0-gf-a0",
        "2725:2020|ty-a0-gf-a0",
        "2725:4020|ty-a0-gf-a0",
        "2725:6020|ty-a0-gf-a0",
        "2725:6024|ty-a0-gf-a0",
        "2725:e020|ty-a0-gf-a0",
        "2725:e024|ty-a0-gf-a0",
        "2726|so-a0-gf-a0",
        "30dc|9000-pu-b0-jf-b0",
        "3165|7265D",
        "3166|7265D",
        "31dc|9000-pu-b0-jf-b0",
        "34f0|Qu-b0-hr-b0",
        "3df0|Qu-b0-hr-b0",
        "422b|6000",
        "422c|6000",
        "4232|5000",
        "4235|5000",
        "4236|5000",
        "4237|5000",
        "4238|6000",
        "4239|6000",
        "423a|5000",
        "423b|5000",
        "423c|5150",
        "423d|5150",
        "43f0|Qu-b0-hr-b0",
        "4df0|Qu-b0-hr-b0",
        "51f0:1551|9000-pu-b0-jf-b0",
        "51f0:1552|9000-pu-b0-jf-b0",
        "51f0:1671|so-a0-gf-a0",
        "51f0:1672|so-a0-gf-a0",
        "51f0:1691|so-a0-gf4-a0",
        "51f0:1692|so-a0-gf4-a0",
        "51f1:1671|so-a0-gf-a0",
        "51f1:1672|so-a0-gf-a0",
        "51f1:1692|so-a0-gf4-a0",
        "54f0:1551|9000-pu-b0-jf-b0",
        "54f0:1552|9000-pu-b0-jf-b0",
        "54f0:1671|so-a0-gf-a0",
        "54f0:1672|so-a0-gf-a0",
        "54f0:1691|so-a0-gf4-a0",
        "54f0:1692|so-a0-gf4-a0",
        "7a70:0090|so-a0-gf-a0",
        "7a70:0098|so-a0-gf-a0",
        "7a70:00b0|so-a0-gf4-a0",
        "7a70:0310|so-a0-gf-a0",
        "7a70:0510|so-a0-gf-a0",
        "7a70:0a10|so-a0-gf-a0",
        "7a70:1551|9000-pu-b0-jf-b0",
        "7a70:1552|9000-pu-b0-jf-b0",
        "7a70:1671|so-a0-gf-a0",
        "7a70:1672|so-a0-gf-a0",
        "7a70:1691|so-a0-gf4-a0",
        "7a70:1692|so-a0-gf4-a0",
        "7af0:0090|so-a0-gf-a0",
        "7af0:0098|so-a0-gf-a0",
        "7af0:00b0|so-a0-gf4-a0",
        "7af0:0310|so-a0-gf-a0",
        "7af0:0510|so-a0-gf-a0",
        "7af0:0a10|so-a0-gf-a0",
        "7af0:1551|9000-pu-b0-jf-b0",
        "7af0:1552|9000-pu-b0-jf-b0",
        "7af0:1671|so-a0-gf-a0",
        "7af0:1672|so-a0-gf-a0",
        "7af0:1691|so-a0-gf4-a0",
        "7af0:1692|so-a0-gf4-a0",
        "7f70|so-a0-gf-a0",
        "a0f0|Qu-b0-hr-b0",
        "a370|9000-pu-b0-jf-b0",
    };

    static boolean fileMatches(String vid, String pid, String driver, FwStore.FwFile f) {
        return fileMatches(vid, pid, driver, null, f);
    }

    static boolean fileMatches(String vid, String pid, String driver, String sub, FwStore.FwFile f) {
        if (devHintHit(f, vid, pid)) return true;
        String[] tokens = tokens(driver);
        // exact static PCI table match (mainly Intel iwlwifi legacy/Qu/SoF)
        if (hasToken(tokens, "iwlwifi")) {
            String fam = pciFam(vid, pid, sub);
            if (fam != null && f.base.startsWith("iwlwifi-" + fam + "-")) return true;
        }
        for (String t : tokens) {
            if (!f.drivers.contains(t)) continue;
            if (t.equals("iwlwifi")) continue; // ambiguous: kernel picks ucode at runtime
            if (t.equals("btusb") && f.base.startsWith("intel/ibt-")) continue; // runtime-derived
            if (f.vendors.isEmpty() || f.vendors.contains(norm(vid))) return true;
        }
        // legacy Intel BT (7260/3160 -> ibt-11-*, 7265/8260? -> ibt-12-*)
        for (String t : tokens) {
            if (!t.contains("btusb")) continue;
            String pref = intelBtLegacyPrefix(pid);
            return pref != null && f.base.startsWith(pref);
        }
        for (String t : tokens) {
            String want = DRIVER_FW.get(t);
            if (want != null && (f.base.equals("rtw88/" + want)
                    || f.base.equals("rtw89/" + want))) {
                return true;
            }
        }
        // v1 fallback: btusb device eats any rtl_bt/ file
        boolean isBt = false;
        for (String t : tokens) if (t.contains("btusb")) isBt = true;
        return isBt && f.drivers.isEmpty() && f.base.startsWith("rtl_bt/");
    }

    /** Legacy ROM 726x load runtime-derived ibt-hw-*.bseq (btintel.c:1520),
     *  not the ibt-11-*.sfi pair; 7265D (0a2b) uses ibt-12-*.sfi. */
    private static String intelBtLegacyPrefix(String pid) {
        if (pid == null) return null;
        String p = norm(pid);
        if (p.equals("07dc") || p.equals("0a2a")) return "intel/ibt-hw-37.7";
        if (p.equals("0a2b")) return "intel/ibt-12-";
        return null;
    }

    /** Exact iwlwifi family from the generated kernel table, or null. */
    private static String pciFam(String vid, String pid, String sub) {
        if (vid == null || pid == null || !"8086".equalsIgnoreCase(norm(vid))) return null;
        String d = norm(pid).replace("0x", "");
        if (!d.matches("[0-9a-f]{4}")) return null;
        String s = norm(sub).replace("0x", "");
        if (s.matches("[0-9a-f]{4}")) {
            for (String e : PCI_MAP) {
                if (e.startsWith(d + ":" + s + "|")) {
                    return e.substring((d + ":" + s + "|").length());
                }
            }
        }
        for (String e : PCI_MAP) {
            if (e.startsWith(d + "|")) return e.substring((d + "|").length());
        }
        return null;
    }

    private static boolean hasToken(String[] tokens, String want) {
        for (String t : tokens) if (t.equals(want)) return true;
        return false;
    }

    static boolean devHintHit(FwStore.FwFile f) { return devHintHit(f, null, null); }

    private static String[] tokens(String driver) {
        String[] raw = (driver == null ? "" : driver).split(";");
        String[] out = new String[raw.length];
        for (int i = 0; i < raw.length; i++) out[i] = norm(raw[i]);
        return out;
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim().toLowerCase().replace("_", "_");
    }

    private static boolean devHintHit(FwStore.FwFile f, String vid, String pid) {
        org.json.JSONArray devs = f.devices;
        if (vid == null || pid == null) return false;
        if (devs != null) {
            for (int i = 0; i < devs.length(); i++) {
                org.json.JSONObject o = devs.optJSONObject(i);
                if (o == null) continue;
                if (o.optString("vid", "").equalsIgnoreCase(vid)
                        && o.optString("pid", "").equalsIgnoreCase(pid)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Human note why a file matched a device, or "" if no match. */
    static String reason(String vid, String pid, String driver, FwStore.FwFile f,
            android.content.res.Resources res) {
        return reason(vid, pid, driver, null, f, res);
    }

    static String reason(String vid, String pid, String driver, String sub,
            FwStore.FwFile f, android.content.res.Resources res) {
        if (devHintHit(f, vid, pid)) return "USB ID " + vid + ":" + pid;
        String[] ts = tokens(driver);
        if (hasToken(ts, "iwlwifi")) {
            String fam = pciFam(vid, pid, sub);
            if (fam != null && f.base.startsWith("iwlwifi-" + fam + "-")) {
                return "PCI " + norm(pid) + (sub == null || sub.isEmpty() ? ""
                        : ":" + norm(sub).replace("0x", "")) + " → iwlwifi-" + fam;
            }
        }
        for (String t : ts) {
            if (!f.drivers.contains(t) || t.equals("iwlwifi")) continue;
            if (f.vendors.isEmpty()) return res.getString(R.string.reason_driver, t);
            if (t.equals("btusb") && f.base.startsWith("intel/ibt-")) continue;
            if (f.vendors.contains(norm(vid))) {
                return res.getString(R.string.reason_vendor, t, norm(vid));
            }
        }
        String legacy = intelBtLegacyPrefix(pid);
        if (legacy != null && ts.length > 0 && f.base.startsWith(legacy)) {
            return "Intel BT " + legacy.replace("intel/", "");
        }
        for (String t : ts) {
            String want = DRIVER_FW.get(t);
            if (want != null && (f.base.equals("rtw88/" + want)
                    || f.base.equals("rtw89/" + want))) {
                return res.getString(R.string.reason_driver, t);
            }
        }
        return "";
    }

    /** Does the device's driver list contain any interesting token? */
    static boolean interestingDriver(String driver) {
        for (String t : tokens(driver)) {
            String known[] = { "btusb", "iwlwifi", "ath9k_htc", "ath10k_pci",
                "ath10k_usb", "ath11k_pci", "ath12k_pci", "carl9170",
                "rtl8xxxu", "rtw_8821cu", "rtw_8723du", "rtw_8703bu",
                "rtw_8812au", "rtw_8814au", "rtw_8822bu", "rtw_8822cu",
                "rtw_8851bu", "rtw_8852au", "rtw_8852bu", "rtw_8852cu",
                "mt7601u", "mt7921u", "mt7921e", "mt7922u", "mt7922e",
                "mt7925u", "mt7925e", "mt7927u", "mt7927e", "brcmfmac",
                "ath3k", "hci_uart" };
            for (String k : known) if (t.equals(k)) return true;
        }
        return false;
    }
}
