package org.los.tv.fwtool;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Per-device screen: matching firmware files from the store manifest,
 * downloadable variants, Apply (bind mount) and Rollback actions.
 */
public class VariantActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView log;
    private Button rb;
    private Button primaryFocus;
    private String vid, pid, product, driver;
    private String sub = "";
    private String kind = "usb";

    static Intent intent(Context ctx, Scanner.UsbDevice d) {
        Intent i = new Intent(ctx, VariantActivity.class);
        i.putExtra("vid", d.vid);
        i.putExtra("pid", d.pid);
        i.putExtra("sub", d.sub);
        i.putExtra("product", d.product);
        i.putExtra("driver", d.driver);
        i.putExtra("dir", d.dir);
        i.putExtra("kind", d.kind);
        return i;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        vid = getIntent().getStringExtra("vid");
        pid = getIntent().getStringExtra("pid");
        String s = getIntent().getStringExtra("sub");
        sub = s == null ? "" : s;
        product = getIntent().getStringExtra("product");
        driver = getIntent().getStringExtra("driver");
        kind = getIntent().getStringExtra("kind");
        setContentView(root());
        new Thread(this::loadStore).start();
    }

    private View root() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Color.BLACK);
        sc.setFillViewport(true);
        columnMain = new LinearLayout(this);
        columnMain.setOrientation(LinearLayout.VERTICAL);
        columnMain.setPadding(48, 32, 48, 48);
        TextView head = new TextView(this);
        head.setText((product == null || product.isEmpty()
                ? getString(R.string.va_unknown_device) : product)
            + "  " + vid + ":" + pid
            + ("pci".equals(kind) ? "  [PCI]" : "")
            + "\n" + getString(R.string.driver_suffix, driver));
        head.setTextColor(Color.WHITE);
        head.setTextSize(24);
        head.setPadding(0, 0, 0, 16);
        columnMain.addView(head);
        log = new TextView(this);
        log.setTextColor(0xFF99CC66);
        log.setTextSize(16);
        log.setPadding(0, 24, 0, 0);
        sc.addView(columnMain);
        return sc;
    }

    private LinearLayout columnMain;

    /** PROGRESS| lines from FwStore.update the log's last line in place. */
    private int progStart = -1;

    private void say(String s) {
        ui.post(() -> {
            if (s.startsWith("PROGRESS|")) {
                String cur = log.getText().toString();
                String line = getString(R.string.download_progress, s.substring(9));
                if (progStart < 0) {
                    progStart = cur.isEmpty() || cur.endsWith("\n") ? cur.length() : cur.length() + 1;
                    log.setText(cur + "\n" + line);
                } else {
                    log.setText(cur.substring(0, progStart) + line);
                }
                return;
            }
            progStart = -1;
            log.setText(log.getText() + "\n" + s);
        });
    }

    private void loadStore() {
        List<FwStore.FwFile> files;
        try {
            files = FwStore.fetchManifest(null, this);
        } catch (Exception e) {
            say(getString(R.string.manifest_failed, e.toString()));
            return;
        }
        final List<FwStore.FwFile> matched = matchFiles(files);
        ui.post(() -> {
            if (matched.isEmpty()) {
                TextView t = new TextView(this);
                t.setText(getString(R.string.no_fw_for_device));
                t.setTextColor(Color.LTGRAY);
                t.setTextSize(18);
                columnMain.addView(t);
                return;
            }
            for (FwStore.FwFile f : matched) addFileBlock(f);
            columnMain.addView(log);
            rb = rebootButton();
            columnMain.addView(rb);
            // D-pad: make sure focus lands on something predictable
            if (primaryFocus != null) primaryFocus.requestFocus();
            else rb.requestFocus();
        });
    }

    private Button rebootButton() {
        Button b = new Button(this);
        b.setText(R.string.reboot);
        b.setOnClickListener(v -> {
            say(getString(R.string.rebooting));
            new Thread(() -> Shell.su("reboot")).start();
        });
        return b;
    }

    // driver name -> firmware base name lookup lives in Matcher (shared
    // with MainActivity and CatalogActivity).

    private List<FwStore.FwFile> matchFiles(List<FwStore.FwFile> all) {
        List<FwStore.FwFile> res = new ArrayList<>();
        for (FwStore.FwFile f : all) {
            if (Matcher.fileMatches(vid, pid, driver, sub, f)) res.add(f);
        }
        return res;
    }

    private void addFileBlock(FwStore.FwFile f) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(24, 16, 24, 16);
        block.setBackgroundColor(0xFF141418);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 32);
        block.setLayoutParams(lp);
        TextView name = new TextView(this);
        name.setText(f.displayName());
        name.setTextSize(20);
        name.setTextColor(Color.WHITE);
        name.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        block.addView(name);
        TextView path = new TextView(this);
        path.setText(f.base);
        path.setTextColor(Color.GRAY);
        path.setTextSize(13);
        path.setPadding(0, 2, 0, 6);
        block.addView(path);
        boolean first = true;
        for (FwStore.Variant v : f.variants) {
            Button b = new Button(this);
            b.setText("↑ " + v.tag + (v.suffix.isEmpty() ? "" : v.suffix)
                + (v.size > 0 ? "  (" + v.size / 1024 + " KiB)" : ""));
            b.setOnClickListener(btn -> new Thread(() -> downloadAndApply(f, v)).start());
            if (first && primaryFocus == null) { first = false; primaryFocus = b; }
            block.addView(b);
        }
        TextView bound = new TextView(this);
        bound.setText(boundLine(f));
        bound.setTextColor(0xFF8888FF);
        bound.setTextSize(14);
        bound.setPadding(0, 8, 0, 8);
        block.addView(bound);
        Button roll = new Button(this);
        roll.setText(R.string.rollback);
        roll.setOnClickListener(btn -> new Thread(() -> doRollback(f)).start());
        block.addView(roll);
        columnMain.addView(block);
    }

    private String boundLine(FwStore.FwFile f) {
        StringBuilder sb = new StringBuilder();
        for (FwStore.Variant v : f.variants) {
            String t = Applier.targetPath(f, v.suffix);
            String src = Applier.boundSource(t);
            if (!src.isEmpty()) {
                sb.append("bind: ").append(src).append(" → ").append(t).append("\n");
            }
        }
        File mir = new File(Applier.MIRROR_ROOT + "/" + f.base);
        sb.append(getString(R.string.stock_state, mir.exists()
            ? getString(R.string.stock_backup_present) : "---"));
        return sb.toString();
    }

    private void downloadAndApply(final FwStore.FwFile f, final FwStore.Variant v) {
        try {
            FirmwareActions.downloadAndApply(this, f, v, s -> say(s));
        } catch (Exception e) {
            say(e.getMessage() != null
                && e.getMessage().startsWith("sha256")
                ? getString(R.string.verify_failed)
                : getString(R.string.download_failed, e.toString()));
        }
    }

    private void doRollback(final FwStore.FwFile f) {
        FirmwareActions.rollback(f);
        say(getString(R.string.rolled_back));
    }

}
