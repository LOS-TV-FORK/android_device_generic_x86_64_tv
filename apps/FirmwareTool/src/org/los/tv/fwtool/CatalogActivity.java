package org.los.tv.fwtool;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Full firmware catalog, one focusable row per ListView item (flat TV
 * pattern): header rows (file group, not focusable) followed by one row
 * per variant and a rollback row, so D-pad navigation is predictable.
 */
public class CatalogActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView countView;
    private ListView list;
    private TextView log;
    private List<FwStore.FwFile> all = new ArrayList<>();
    private List<Row> rows = new ArrayList<>();
    private FileAdapter adapter;
    private List<Scanner.UsbDevice> devices = new ArrayList<>();
    private String roleFilter = ""; // "" | "wifi" | "bt"
    private String vendorFilter = ""; // "" | rtl | intel | qca | mtk | brcm | other

    /** One flat row of the catalog. */
    private static final class Row {
        static final int HEADER = 0, VARIANT = 1, ROLLBACK = 2;
        int kind;
        FwStore.FwFile file;
        FwStore.Variant variant;
        String reason;
        Scanner.UsbDevice hit;
    }

    static Intent intent(Context ctx) {
        return new Intent(ctx, CatalogActivity.class);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(root());
        new Thread(() -> {
            List<Scanner.UsbDevice> devs = Scanner.scanHardware();
            List<FwStore.FwFile> files = null;
            try {
                files = FwStore.fetchManifest(s -> {}, this);
            } catch (Exception e) {
                say(getString(R.string.manifest_failed, e.toString()));
            }
            if (files != null) FwStore.sortFiles(files);
            all = files == null ? new ArrayList<>() : files;
            devices = devs;
            ui.post(this::rebuild);
        }).start();
    }

    private View root() {
        LinearLayout columnMain = new LinearLayout(this);
        columnMain.setOrientation(LinearLayout.VERTICAL);
        columnMain.setBackgroundColor(Color.BLACK);
        columnMain.setPadding(48, 32, 48, 48);
        TextView head = new TextView(this);
        head.setText(R.string.catalog_title);
        head.setTextColor(Color.WHITE);
        head.setTextSize(26);
        head.setPadding(0, 0, 0, 12);
        columnMain.addView(head);
        TextView hint = new TextView(this);
        hint.setText(R.string.catalog_hint);
        hint.setTextColor(Color.LTGRAY);
        hint.setTextSize(15);
        hint.setPadding(0, 0, 0, 24);
        columnMain.addView(hint);
        addFilterRow(columnMain);
        addVendorRow(columnMain);

        countView = new TextView(this);
        countView.setTextColor(0xFF888888);
        countView.setTextSize(15);
        countView.setPadding(0, 16, 0, 8);
        columnMain.addView(countView);

        list = new ListView(this);
        list.setDivider(null);
        list.setItemsCanFocus(true);
        list.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        list.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        adapter = new FileAdapter();
        list.setAdapter(adapter);
        columnMain.addView(list);

        log = new TextView(this);
        log.setTextColor(0xFF99CC66);
        log.setTextSize(15);
        log.setPadding(0, 24, 0, 0);
        columnMain.addView(log);
        return columnMain;
    }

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

    private void rebuild() {
        rows.clear();
        int files = 0;
        for (FwStore.FwFile f : all) {
            if ("wifi".equals(roleFilter) && !"wifi".equals(f.role)) continue;
            if ("bt".equals(roleFilter) && !"bt".equals(f.role)) continue;
            String vend = FwStore.vendorOf(f.base);
            if (!vendorFilter.isEmpty() && !vendorFilter.equals(vend)) continue;
            files++;
            String reason = "";
            Scanner.UsbDevice hit = null;
            for (Scanner.UsbDevice d : devices) {
                reason = Matcher.reason(d.vid, d.pid, d.driver, d.sub, f,
                        getResources());
                if (!reason.isEmpty()) { hit = d; break; }
            }
            Row head = new Row();
            head.kind = Row.HEADER;
            head.file = f;
            head.reason = reason;
            head.hit = hit;
            rows.add(head);
            for (FwStore.Variant v : f.variants) {
                Row r = new Row();
                r.kind = Row.VARIANT;
                r.file = f;
                r.variant = v;
                rows.add(r);
            }
            Row roll = new Row();
            roll.kind = Row.ROLLBACK;
            roll.file = f;
            rows.add(roll);
        }
        countView.setText(getString(R.string.catalog_count,
            files, all.size(), rows.size()));
        adapter.notifyDataSetChanged();
        list.setSelection(0);
    }

    /** Vendor groups for the catalog, derived from the file path. */
    private static final Vec[] VENDOR_OPTS = {
        new Vec("", R.string.vendor_all),
        new Vec("rtl", -1),
        new Vec("intel", -1),
        new Vec("qca", -1),
        new Vec("mtk", -1),
        new Vec("brcm", -1),
        new Vec("other", R.string.vendor_other)
    };

    private static class Vec {
        final String key;
        final int res;
        Vec(String key, int res) { this.key = key; this.res = res; }
    }

    private void addVendorRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, 0, 0, 16);
        for (Vec o : VENDOR_OPTS) {
            Button b = new Button(this);
            b.setText(o.res != -1 ? getString(o.res) : o.key.toUpperCase());
            b.setTextSize(13);
            b.setPadding(0, 0, 0, 0);
            b.setAllCaps(false);
            b.setOnClickListener(v -> {
                vendorFilter = o.key;
                rebuild();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(0, 0, 8, 0);
            b.setLayoutParams(lp);
            row.addView(b);
        }
        parent.addView(row);
    }

    private void addFilterRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 8, 0, 16);
        String[][] opts = { { "", getString(R.string.filter_all) },
            { "wifi", getString(R.string.filter_wifi) },
            { "bt", getString(R.string.filter_bt) } };
        for (String[] o : opts) {
            Button b = new Button(this);
            b.setText(o[1]);
            b.setOnClickListener(v -> {
                roleFilter = o[0];
                rebuild();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(0, 0, 12, 0);
            b.setLayoutParams(lp);
            row.addView(b);
            if (o[0].equals(roleFilter)) b.requestFocus();
        }
        parent.addView(row);
    }

    private class FileAdapter extends BaseAdapter {
        @Override public int getCount() { return rows.size(); }
        @Override public Object getItem(int position) { return rows.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public int getViewTypeCount() { return 3; }
        @Override public int getItemViewType(int position) { return rows.get(position).kind; }
        @Override public View getView(int position, View convertView, ViewGroup parent) {
            Row r = rows.get(position);
            if (r.kind == Row.HEADER) return headerView(r, convertView);
            if (r.kind == Row.VARIANT) return variantView(r, convertView);
            return rollbackView(r, convertView);
        }
        @Override public boolean isEnabled(int position) {
            return rows.get(position).kind != Row.HEADER;
        }
    }

    private boolean matched(Row r) { return r.hit != null; }

    private View headerView(Row r, View cv) {
        LinearLayout block = (cv instanceof LinearLayout) ? (LinearLayout) cv
            : newLinearLayout();
        block.setBackgroundColor(matched(r) ? 0xFF10240f : 0xFF141418);
        if (block.getChildCount() == 0) {
            TextView name = new TextView(this);
            name.setTextSize(20);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setPadding(0, 10, 0, 0);
            block.addView(name);
            TextView sub = new TextView(this);
            sub.setTextSize(13);
            sub.setPadding(0, 0, 0, 2);
            block.addView(sub);
        }
        TextView name = (TextView) block.getChildAt(0);
        name.setText((matched(r) ? "→ " : "") + r.file.displayName()
            + (r.file.variants.size() == 1 ? ""
                : getString(R.string.variants_count, r.file.variants.size())));
        name.setTextColor(matched(r) ? 0xFF66E066 : Color.WHITE);
        TextView sub = (TextView) block.getChildAt(1);
        StringBuilder sb = new StringBuilder(r.file.base);
        if (matched(r)) {
            sb.append(getString(R.string.reason_on_machine))
              .append(r.hit.product.isEmpty() ? r.hit.dirTail() : r.hit.product)
              .append(" ").append(r.hit.vid).append(":").append(r.hit.pid)
              .append(" [").append(r.reason).append("]");
        } else if (!r.file.aliases.isEmpty()) {
            sb.append("   ≈ ").append(android.text.TextUtils.join(", ", r.file.aliases));
        }
        sub.setText(sb.toString());
        sub.setTextColor(matched(r) ? 0xFF66E066 : Color.GRAY);
        return block;
    }

    private View variantView(Row r, View cv) {
        Button b = (cv instanceof Button) ? (Button) cv : newButton();
        b.setText("↑  " + r.variant.tag + (r.variant.suffix.isEmpty() ? "" : r.variant.suffix)
            + (r.variant.size > 0 ? "  (" + r.variant.size / 1024 + " KiB)" : ""));
        b.setTextColor(matched(r) ? 0xFF66E066 : Color.WHITE);
        b.setOnClickListener(btn -> new Thread(() -> {
            try {
                FirmwareActions.downloadAndApply(this, r.file, r.variant, s -> say(s));
            } catch (Exception e) {
                say(getString(R.string.download_failed, e.toString()));
            }
        }).start());
        return b;
    }

    private View rollbackView(Row r, View cv) {
        Button b = (cv instanceof Button) ? (Button) cv : newButton();
        b.setText(getString(R.string.rollback));
        b.setTextColor(matched(r) ? 0xFF66E066 : Color.WHITE);
        b.setOnClickListener(btn -> new Thread(() -> {
            FirmwareActions.rollback(r.file);
            say(getString(R.string.rolled_back));
        }).start());
        return b;
    }

    private LinearLayout newLinearLayout() {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.setPadding(24, 10, 24, 12);
        return block;
    }

    private Button newButton() {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setTextSize(18);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(24, 0, 24, 6);
        b.setLayoutParams(lp);
        return b;
    }

}
