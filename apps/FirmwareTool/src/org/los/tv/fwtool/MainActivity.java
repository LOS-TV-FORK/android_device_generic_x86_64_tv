package org.los.tv.fwtool;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

/**
 * TV-friendly device list (D-pad navigable: every row hosts one focusable
 * Button). Pure programmatic UI, no XML layouts: a scrollable column of
 * large cards, each launching VariantActivity. Cards show the matched
 * store entry (human label) highlighted green.
 */
public class MainActivity extends Activity {
    private LinearLayout column;
    private TextView status;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(buildUi());
        refresh();
    }

    private View buildUi() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(Color.BLACK);
        sc.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 32, 48, 48);
        TextView title = new TextView(this);
        title.setText(R.string.scan_title);
        title.setTextSize(28);
        title.setTextColor(Color.WHITE);
        title.setPadding(0, 0, 0, 24);
        root.addView(title);
        Button refresh = new Button(this);
        refresh.setText(R.string.refresh);
        refresh.setOnClickListener(v -> refresh());
        root.addView(refresh);
        Button catalog = new Button(this);
        catalog.setText(R.string.catalog_title);
        catalog.setOnClickListener(v -> startActivity(CatalogActivity.intent(this)));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(0, 12, 0, 0);
        catalog.setLayoutParams(clp);
        root.addView(catalog);
        status = new TextView(this);
        status.setTextColor(Color.LTGRAY);
        status.setTextSize(16);
        status.setPadding(0, 16, 0, 16);
        root.addView(status);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column);
        sc.addView(root);
        refresh.requestFocus();
        return sc;
    }

    private void refresh() {
        status.setText("");
        column.removeAllViews();
        new Thread(() -> {
            final List<Scanner.UsbDevice> devs = Scanner.scanHardware();
            List<FwStore.FwFile> store = null;
            try {
                store = FwStore.fetchManifest(null, this);
            } catch (Exception ignored) {
            }
            if (store != null) FwStore.sortFiles(store);
            final List<FwStore.FwFile> fw = store;
            ui.post(() -> {
                if (fw == null) {
                    status.setText(R.string.manifest_unreachable_hint);
                }
                if (devs.isEmpty()) {
                    TextView t = new TextView(this);
                    t.setText(R.string.no_devices_found);
                    t.setTextColor(Color.LTGRAY);
                    t.setTextSize(18);
                    column.addView(t);
                    return;
                }
                for (Scanner.UsbDevice d : devs) {
                    column.addView(card(d, fw));
                }
            });
        }).start();
    }

    private View card(final Scanner.UsbDevice d, final List<FwStore.FwFile> fw) {
        FwStore.FwFile match = null;
        String reason = "";
        if (fw != null) {
            for (FwStore.FwFile f : fw) {
                String r = Matcher.reason(d.vid, d.pid, d.driver, d.sub, f,
                        getResources());
                if (!r.isEmpty()) { match = f; reason = r; break; }
            }
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(24, 16, 24, 16);
        card.setBackgroundColor(matchAccentBg(match));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 24);
        card.setLayoutParams(lp);
        TextView name = new TextView(this);
        name.setText((d.product == null || d.product.isEmpty() ? d.dirTail() : d.product)
            + "   " + d.vid + ":" + d.pid
            + ("pci".equals(d.kind) ? "  [PCI]" : ""));
        name.setTextColor(Color.WHITE);
        name.setTextSize(22);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(name);
        if (match != null) {
            // highlighted: on-computer device matched a store entry
            TextView hit = new TextView(this);
            hit.setText("[" + reason + "]  " + match.displayName()
                + "  ->  " + match.base);
            hit.setTextColor(0xFF66E066);
            hit.setTextSize(16);
            hit.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(hit);
        }
        TextView info = new TextView(this);
        info.setText(d.dir + (d.driver.isEmpty() ? "" :
            getString(R.string.driver_suffix, d.driver)));
        info.setTextColor(Color.GRAY);
        info.setTextSize(14);
        card.addView(info);
        Button open = new Button(this);
        open.setText(R.string.variants_title);
        open.setOnClickListener(v -> startActivity(VariantActivity.intent(this, d)));
        card.addView(open);
        return card;
    }

    private int matchAccentBg(FwStore.FwFile matched) {
        return matched != null ? 0xFF10240f : 0xFF1B1B1F; // dark green hit vs normal card
    }

    private String dirTail(String dir) {
        int i = dir.lastIndexOf('/');
        return i < 0 ? dir : dir.substring(i + 1);
    }
}
