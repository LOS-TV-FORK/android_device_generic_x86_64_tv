package org.los.tv.fwtool;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Enumerates USB + PCI devices from sysfs and keeps the ones a firmware
 * store could ever care about (Wi-Fi/BT dongles and cards). Direct reads
 * work on most sysfs nodes; on permission failure we retry via su cat.
 */
final class Scanner {
    private Scanner() {}

    /** One candidate device (device-level entry, interface drivers merged). */
    static final class UsbDevice {
        String dir;      // /sys/bus/usb/devices/1-2 or /sys/bus/pci/devices/...
        String kind = "usb";  // "usb" | "pci"
        String vid = "";
        String pid = "";
        String sub = "";      // PCI subsystem_device (distinguishes 7260/3160/...)
        String product = "";
        String driver = "";   // driver, e.g. rtw_8821cu / iwlwifi
        @Override public String toString() {
            return (product.isEmpty() ? dirTail() : product)
                + "  [" + vid + ":" + pid + (driver.isEmpty() ? "" : ("  " + driver)) + "]";
        }
        String dirTail() {
            int i = dir.lastIndexOf('/');
            return i < 0 ? dir : dir.substring(i + 1);
        }
    }

    static List<UsbDevice> scanHardware() {
        List<UsbDevice> res = new ArrayList<>();
        scanUsb(res);
        scanPci(res);
        return res;
    }

    private static void scanUsb(List<UsbDevice> res) {
        File usb = new File("/sys/bus/usb/devices");
        File[] entries = usb.listFiles();
        if (entries == null) return;
        for (File f : entries) {
            String name = f.getName();
            if (!name.matches("([0-9]+-[0-9.]+?)(:[0-9.]+)?") || name.contains(":")) continue;
            File dev = f.getAbsoluteFile();
            if (!dev.isDirectory() || !exists(dev, "idVendor")) continue;
            String vid = text(dev, "idVendor");
            String pid = text(dev, "idProduct");
            String drv = ifaceDrivers(entries, name);
            // keep the device when something about it is interesting:
            // a Wi-Fi/BT-relevant driver bound to it, or a known rf vendor ID
            boolean keep = Matcher.interestingDriver(drv);
            if (!keep) keep = isKnownDuvidScanningOnly(vid);
            if (!keep) continue;
            UsbDevice d = new UsbDevice();
            d.dir = dev.getAbsolutePath();
            d.vid = vid;
            d.pid = pid == null ? "" : pid.trim();
            d.product = text(dev, "product");
            d.driver = drv;
            res.add(d);
        }
    }

    private static final String[] KNOWN_USB_VENDORS =
        { "0bda", "8087", "0cf3", "0a5c", "0bb4", "0e8d", "413c" };

    private static boolean isKnownDuvidScanningOnly(String vid) {
        for (String v : KNOWN_USB_VENDORS) if (v.equalsIgnoreCase(vid)) return true;
        return false;
    }

    private static String ifaceDrivers(File[] entries, String devName) {
        StringBuilder drv = new StringBuilder();
        for (File e2 : entries) {
            if (!e2.getName().startsWith(devName + ":")) continue;
            File first = new File(e2, "driver");
            String s = first != null ? readLink(first) : null;
            if (s != null) {
                String dn = new File(s).getName();
                if (drv.length() == 0) drv.append(dn);
                else if (!drv.toString().contains(dn)) drv.append(';').append(dn);
            }
        }
        return drv.toString();
    }

    private static void scanPci(List<UsbDevice> res) {
        File pci = new File("/sys/bus/pci/devices");
        File[] entries = pci.listFiles();
        if (entries == null) return;
        for (File f : entries) {
            if (!f.isDirectory()) continue;
            String drv = readLink(new File(f, "driver"));
            String dn = drv.isEmpty() ? "" : new File(drv).getName();
            if (!Matcher.interestingDriver(dn) && !dn.equals("iwlwifi")
                    && !dn.equals("brcmfmac")) continue;
            UsbDevice d = new UsbDevice();
            d.kind = "pci";
            d.dir = f.getAbsolutePath();
            d.vid = text(f, "vendor").replace("0x", "").toLowerCase();
            d.pid = text(f, "device").replace("0x", "").toLowerCase();
            d.sub = text(f, "subsystem_device").replace("0x", "").toLowerCase();
            d.driver = dn;
            d.product = "PCI " + dn;
            res.add(d);
        }
    }

    private static boolean exists(File dir, String f) {
        return new File(dir, f).exists() || suProbe(dir + "/" + f);
    }

    private static boolean suProbe(String path) {
        // cheap check without flooding su prompts: stat through ls once
        return Shell.su("ls " + path + " >/dev/null 2>&1 && echo ok").out.contains("ok");
    }

    static String text(File dir, String f) {
        File file = new File(dir, f);
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] b = new byte[512];
            int n = in.read(b);
            return n <= 0 ? "" : new String(b, 0, n).trim();
        } catch (Exception e) {
            Shell.Result r = Shell.su("cat " + file.getAbsolutePath());
            return r.ok() ? r.out.trim() : "";
        }
    }

    static String readText(File f) {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[512];
            int n = in.read(b);
            return n <= 0 ? "" : new String(b, 0, n).trim();
        } catch (Exception e) {
            Shell.Result r = Shell.su("cat " + f.getAbsolutePath());
            return r.ok() ? r.out.trim() : "";
        }
    }

    static String readLink(File f) {
        try {
            String l = f.getCanonicalPath();
            return l;
        } catch (Exception e) {
            return Shell.su("readlink -f " + f.getAbsolutePath()).out.trim();
        }
    }
}
