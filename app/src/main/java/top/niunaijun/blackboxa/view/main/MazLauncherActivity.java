package top.niunaijun.blackboxa.view.main;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Html;
import android.widget.ScrollView;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.maz.keyauth.MazAssets;
import com.maz.keyauth.MazKeyAuth;
import com.maz.keyauth.MazKeyOverlay;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import top.niunaijun.blackbox.BlackBoxCore;
import top.niunaijun.blackbox.core.env.BEnvironment;
import top.niunaijun.blackbox.entity.pm.InstallResult;

/** MAZ Carrom launcher: key login, then runs Carrom inside the virtual space with the MAZ libs. */
public class MazLauncherActivity extends Activity {
    private static final String REAL_PKG = "com.miniclip.carrom";
    private static final String PLAY_URL = "https://play.google.com/store/apps/details?id=" + REAL_PKG;
    private static final String RELEASE_API = "https://api.github.com/repos/koinakahy/Pichkari-wabaa/releases/tags/Carrom";
    private static final int USER = 0;
    private String expectSha = null;
    private String assetId = "";

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status;
    private ProgressBar bar;
    private Button launch;
    private volatile boolean verified = false;
    private volatile boolean busy = false;

    private TextView stat;
    private View dot;
    private MazKeyOverlay keys;
    private boolean pendingLaunch = false;

    private File marker() { return new File(getFilesDir(), "maz_ok"); }
    private void setMarker(boolean on) {
        try { if (on) marker().createNewFile(); else marker().delete(); } catch (Exception ignored) {}
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(r));
        return g;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        byte[] logo = null;
        try (InputStream in = getAssets().open("maz_logo.jpg")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            copy(in, bo);
            logo = bo.toByteArray();
        } catch (Exception ignored) {}
        MazAssets.LOGO = logo;
        setMarker(false);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF000000);
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(78), dp(18), dp(120));
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));

        // header
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView iv = new ImageView(this);
        if (logo != null) iv.setImageBitmap(BitmapFactory.decodeByteArray(logo, 0, logo.length));
        head.addView(iv, new LinearLayout.LayoutParams(dp(64), dp(64)));
        LinearLayout tc = new LinearLayout(this);
        tc.setOrientation(LinearLayout.VERTICAL);
        tc.setPadding(dp(12), 0, 0, 0);
        TextView title = new TextView(this);
        title.setText(Html.fromHtml("MAZ<font color='#FF3B1F'>.CARROM</font>"));
        title.setTextColor(Color.WHITE);
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        tc.addView(title);
        TextView ver = new TextView(this);
        ver.setText("v1.0.0");
        ver.setTextColor(0xFF8A7A75);
        ver.setTextSize(14);
        tc.addView(ver);
        head.addView(tc, new LinearLayout.LayoutParams(0, -2, 1f));
        col.addView(head);

        View line = new View(this);
        line.setBackgroundColor(0xFF2A1A18);
        LinearLayout.LayoutParams lnp = new LinearLayout.LayoutParams(-1, 2);
        lnp.topMargin = dp(16);
        col.addView(line, lnp);

        // banner
        LinearLayout ban = new LinearLayout(this);
        ban.setOrientation(LinearLayout.VERTICAL);
        ban.setGravity(Gravity.CENTER_VERTICAL);
        ban.setPadding(dp(22), dp(24), dp(22), dp(24));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF2A0606, 0xFF7A1208, 0xFFE5420F});
        bg.setCornerRadius(dp(24));
        ban.setBackground(bg);
        TextView bt = new TextView(this);
        bt.setText("Play like a pro");
        bt.setTextColor(Color.WHITE); bt.setTextSize(26); bt.setTypeface(Typeface.DEFAULT_BOLD);
        ban.addView(bt);
        TextView bs = new TextView(this);
        bs.setText("Trails, power rings and pocket effects");
        bs.setTextColor(0xFFFFE2D6); bs.setTextSize(14);
        ban.addView(bs);
        LinearLayout.LayoutParams bpp = new LinearLayout.LayoutParams(-1, -2);
        bpp.topMargin = dp(16);
        col.addView(ban, bpp);

        // carrom card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(round(0xFF0E0E10, 24));
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView gi = new ImageView(this);
        try { gi.setImageDrawable(getPackageManager().getApplicationIcon(REAL_PKG)); }
        catch (Exception e) { if (logo != null) gi.setImageBitmap(BitmapFactory.decodeByteArray(logo, 0, logo.length)); }
        row.addView(gi, new LinearLayout.LayoutParams(dp(66), dp(66)));
        LinearLayout nc = new LinearLayout(this);
        nc.setOrientation(LinearLayout.VERTICAL);
        nc.setPadding(dp(14), 0, 0, 0);
        TextView gn = new TextView(this);
        gn.setText("Carrom Pool");
        gn.setTextColor(Color.WHITE); gn.setTextSize(21); gn.setTypeface(Typeface.DEFAULT_BOLD);
        nc.addView(gn);
        LinearLayout sr = new LinearLayout(this);
        sr.setGravity(Gravity.CENTER_VERTICAL);
        dot = new View(this);
        sr.addView(dot, new LinearLayout.LayoutParams(dp(9), dp(9)));
        stat = new TextView(this);
        stat.setTextColor(0xFFD9CFCB); stat.setTextSize(15);
        stat.setPadding(dp(8), 0, 0, 0);
        sr.addView(stat);
        nc.addView(sr);
        row.addView(nc, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(row);

        status = new TextView(this);
        status.setTextColor(0xFF9A8A85); status.setTextSize(13);
        status.setPadding(0, dp(12), 0, 0);
        card.addView(status);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.GONE);
        LinearLayout.LayoutParams bpr = new LinearLayout.LayoutParams(-1, dp(6));
        bpr.topMargin = dp(8);
        card.addView(bar, bpr);

        launch = new Button(this);
        launch.setText(canOverlay() ? "Launch" : "Setup");
        launch.setAllCaps(false);
        launch.setTextColor(Color.WHITE); launch.setTextSize(18);
        launch.setTypeface(Typeface.DEFAULT_BOLD);
        launch.setBackground(round(0xFFB3120C, 26));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
        lp.topMargin = dp(16);
        card.addView(launch, lp);
        launch.setOnClickListener(v -> onLaunch());
        LinearLayout.LayoutParams cpp = new LinearLayout.LayoutParams(-1, -2);
        cpp.topMargin = dp(18);
        col.addView(card, cpp);

        pages = new View[]{sv, buildKeyPage(), buildSellerPage(), buildMorePage()};
        for (View pg : pages) root.addView(pg, new FrameLayout.LayoutParams(-1, -1));
        // bottom nav
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setPadding(dp(8), dp(8), dp(8), dp(8));
        nav.setBackground(round(0xFF1A1214, 36));
        String[] names = {"Home", "Key", "Seller", "More"};
        String[] glyph = {"\u2302", "\u26BF", "\u263A", "\u22EF"};
        navItems = new TextView[4];
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView t = new TextView(this);
            t.setText(glyph[i] + "\n" + names[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(12);
            t.setPadding(dp(8), dp(6), dp(8), dp(6));
            t.setOnClickListener(v -> showPage(idx));
            navItems[i] = t;
            nav.addView(t, new LinearLayout.LayoutParams(dp(78), -2));
        }
        FrameLayout.LayoutParams np = new FrameLayout.LayoutParams(-2, -2);
        np.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        np.bottomMargin = dp(18);
        root.addView(nav, np);
        showPage(0);
        ui.post(tickKey);
        setContentView(root);
        refreshStatus();

        keys = MazKeyOverlay.create(this, new MazKeyOverlay.Listener() {
            @Override public void onVerified(MazKeyAuth.KeyInfo info) {
                verified = true;
                setMarker(true);
                if (pendingLaunch) { pendingLaunch = false; onLaunch(); }
            }
            @Override public void onExpired() {
                verified = false;
                setMarker(false);
                pendingLaunch = false;
            }
            @Override public void onCancelled() { pendingLaunch = false; }
        });
    }

    @Override protected void onResume() { super.onResume(); if (stat != null) refreshStatus(); }

    private void refreshStatus() {
        launch.setText(canOverlay() ? "Launch" : "Setup");
        String v = null;
        try { v = getPackageManager().getPackageInfo(REAL_PKG, 0).versionName; } catch (Exception ignored) {}
        boolean ok = v != null;
        stat.setText(ok ? "Installed \u00b7 " + v : "Not installed");
        dot.setBackground(round(ok ? 0xFFFF3B1F : 0xFF777777, 5));
        if (!busy) status.setText(ok ? "Ready" : "Install Carrom Pool from the Play Store first");
    }


    private View[] pages;
    private TextView[] navItems;
    private TextView keyTimer, keyState;
    private TextView gmsStat;

    private void showPage(int i) {
        for (int k = 0; k < pages.length; k++) {
            pages[k].setVisibility(k == i ? View.VISIBLE : View.GONE);
            navItems[k].setTextColor(k == i ? 0xFFFF3B1F : 0xFF8A7A75);
            navItems[k].setBackground(k == i ? round(0xFF3A0E0A, 26) : null);
        }
    }

    private final Runnable tickKey = new Runnable() {
        @Override public void run() {
            if (keyTimer != null && keys != null) {
                long ms = keys.millisLeft();
                if (ms > 0) {
                    keyTimer.setText(MazKeyOverlay.formatLeft(ms));
                    keyState.setText("Key active");
                } else {
                    keyTimer.setText("--");
                    keyState.setText("No active key. Tap Launch to log in.");
                }
            }
            ui.postDelayed(this, 1000);
        }
    };

    private LinearLayout pageBase(String heading) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(18), dp(78), dp(18), dp(120));
        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextColor(Color.WHITE); h.setTextSize(26); h.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(h);
        return col;
    }
    private ScrollView wrap(LinearLayout col) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        sv.setBackgroundColor(0xFF000000);
        sv.addView(col, new ViewGroup.LayoutParams(-1, -2));
        return sv;
    }
    private LinearLayout cardBox() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(20), dp(20), dp(20), dp(20));
        c.setBackground(round(0xFF0E0E10, 24));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(16);
        c.setLayoutParams(lp);
        return c;
    }
    private TextView tv(String t, int size, int color, boolean bold) {
        TextView x = new TextView(this);
        x.setText(t); x.setTextSize(size); x.setTextColor(color);
        if (bold) x.setTypeface(Typeface.DEFAULT_BOLD);
        return x;
    }
    private Bitmap asset(String n) {
        try (InputStream in = getAssets().open(n)) { return BitmapFactory.decodeStream(in); } catch (Exception e) { return null; }
    }
    private Button redBtn(String t) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setTextColor(Color.WHITE);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(round(0xFFB3120C, 22));
        return b;
    }
    private void open(String url) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); } catch (Exception e) { say("Could not open link"); }
    }

    private View buildKeyPage() {
        LinearLayout col = pageBase("Key");
        LinearLayout c = cardBox();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView vip = tv("VIP MEMBERSHIP", 22, 0xFFFFC94D, true);
        vip.setLetterSpacing(0.15f);
        c.addView(vip);
        keyState = tv("No active key", 13, 0xFF9A8A85, false);
        keyState.setPadding(0, dp(6), 0, dp(14));
        c.addView(keyState);
        keyTimer = tv("--", 30, 0xFFFF7A18, true);
        keyTimer.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        c.addView(keyTimer);
        TextView sold = tv("Sold to you by @mazmodz", 14, 0xFFF2E9E4, false);
        sold.setPadding(0, dp(18), 0, 0);
        c.addView(sold);
        col.addView(c);
        return wrap(col);
    }

    private View buildSellerPage() {
        LinearLayout col = pageBox("Seller");
        return wrap(col);
    }
    private LinearLayout pageBox(String heading) {
        LinearLayout col = pageBase(heading);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setBackground(round(0xFF0E0E10, 24));
        ImageView lg = new ImageView(this);
        if (MazAssets.LOGO != null) lg.setImageBitmap(BitmapFactory.decodeByteArray(MazAssets.LOGO, 0, MazAssets.LOGO.length));
        row.addView(lg, new LinearLayout.LayoutParams(dp(56), dp(56)));
        View sp = new View(this);
        row.addView(sp, new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(tv("MAZ MODZ", 20, Color.WHITE, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(16);
        col.addView(row, lp);
        row.setOnClickListener(v -> showSellerDialog());
        return col;
    }

    private void contactRow(LinearLayout parent, String icon, String text, String url) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        ImageView ic = new ImageView(this);
        ic.setImageBitmap(asset(icon));
        r.addView(ic, new LinearLayout.LayoutParams(dp(38), dp(38)));
        TextView t = tv(text, 16, Color.WHITE, false);
        t.setPadding(dp(12), 0, 0, 0);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        Button b = redBtn("Open");
        b.setOnClickListener(v -> open(url));
        r.addView(b, new LinearLayout.LayoutParams(dp(84), dp(42)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(18);
        parent.addView(r, lp);
    }

    private void showSellerDialog() {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        FrameLayout fl = new FrameLayout(this);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(dp(22), dp(26), dp(22), dp(24));
        c.setBackground(round(0xFF0E0E10, 24));
        ImageView lg = new ImageView(this);
        if (MazAssets.LOGO != null) lg.setImageBitmap(BitmapFactory.decodeByteArray(MazAssets.LOGO, 0, MazAssets.LOGO.length));
        c.addView(lg, new LinearLayout.LayoutParams(dp(110), dp(110)));
        TextView nm = tv("MAZ MODZ", 22, Color.WHITE, true);
        nm.setPadding(0, dp(8), 0, dp(4));
        c.addView(nm);
        contactRow(c, "ic_telegram.png", "@gojo308", "https://t.me/gojo308");
        contactRow(c, "ic_whatsapp.png", "+91 7275800939", "https://wa.me/917275800939");
        fl.addView(c, new FrameLayout.LayoutParams(dp(320), -2));
        TextView x = tv("\u2715", 20, Color.WHITE, true);
        x.setGravity(Gravity.CENTER);
        x.setBackground(round(0xFF2A1210, 20));
        x.setOnClickListener(v -> dlg.dismiss());
        FrameLayout.LayoutParams xp = new FrameLayout.LayoutParams(dp(40), dp(40));
        xp.gravity = Gravity.TOP | Gravity.END;
        xp.topMargin = dp(10); xp.rightMargin = dp(10);
        fl.addView(x, xp);
        dlg.setContentView(fl);
        if (dlg.getWindow() != null) dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        dlg.show();
    }

    private View buildMorePage() {
        LinearLayout col = pageBase("More");
        LinearLayout c = cardBox();
        TextView t = tv("Telegram channel", 18, Color.WHITE, true);
        c.addView(t);
        TextView l = tv("t.me/mazmodz", 14, 0xFF9A8A85, false);
        l.setPadding(0, dp(4), 0, dp(12));
        c.addView(l);
        Button join = redBtn("Join");
        join.setOnClickListener(v -> open("https://t.me/mazmodz"));
        c.addView(join, new LinearLayout.LayoutParams(-1, dp(48)));
        col.addView(c);

        LinearLayout g = cardBox();
        g.addView(tv("Google services", 18, Color.WHITE, true));
        TextView gd = tv("Lets you sign in with Google inside the game.", 14, 0xFF9A8A85, false);
        gd.setPadding(0, dp(4), 0, dp(8));
        g.addView(gd);
        gmsStat = tv("", 13, 0xFFFF7A18, false);
        gmsStat.setPadding(0, 0, 0, dp(10));
        g.addView(gmsStat);
        Button gb = redBtn("Install Google services");
        gb.setOnClickListener(v -> installGms());
        g.addView(gb, new LinearLayout.LayoutParams(-1, dp(48)));
        col.addView(g);
        return wrap(col);
    }

    // microG (open source Google services) installed into the virtual space; credit: WhySoXlox
    private static final String[][] MICROG = {
        {"https://github.com/microg/GmsCore/releases/download/v0.3.18.252432/com.google.android.gms-252432036.apk", "com.google.android.gms", "108520063", "1094fa60ace2367ac52bd08d1bd4f33fa8144ba930e355121b28234b8ebbf382"},
        {"https://github.com/microg/GsfProxy/releases/download/v0.1.0/GsfProxy.apk", "com.google.android.gsf", "21872", "86891b174301f06a1c84187b545a0a2a57044c6b768f3e84e865908743349692"},
        {"https://github.com/microg/GmsCore/releases/download/v0.3.18.252432/com.android.vending-84022636.apk", "com.android.vending", "4212484", "3f1bde2f72bca746fbb53b61a32c2a85fcb026f886ee96d6fe9a05de9a6c6d5b"},
    };

    private void installGms() {
        gmsStat.setText("Installing... please wait");
        new Thread(() -> {
            String msg;
            try {
                for (int i = 0; i < MICROG.length; i++) {
                    String[] m = MICROG[i];
                    final int n = i + 1;
                    ui.post(() -> gmsStat.setText("Downloading Google services " + n + "/3..."));
                    File f = new File(getCacheDir(), "microg-" + m[1] + ".apk");
                    boolean good = f.exists() && f.length() == Long.parseLong(m[2]) && m[3].equalsIgnoreCase(sha256(f));
                    if (!good) {
                        expectSha = null;           // hash is checked right below
                        download(m[0], f);
                        if (f.length() != Long.parseLong(m[2]) || !m[3].equalsIgnoreCase(sha256(f))) {
                            f.delete();
                            throw new Exception("download corrupt, try again");
                        }
                    }
                    ui.post(() -> gmsStat.setText("Installing " + n + "/3..."));
                    if (BlackBoxCore.get().isInstalled(m[1], USER)) BlackBoxCore.get().uninstallPackageAsUser(m[1], USER);
                    InstallResult r = BlackBoxCore.get().installPackageAsUser(f, USER);
                    if (!r.success) throw new Exception(m[1] + ": " + r.msg);
                }
                msg = "Google services (microG) installed. Restart the game, then try Google login.";
            } catch (Throwable t) { msg = "Failed: " + t.getMessage(); }
            final String mm = msg;
            ui.post(() -> gmsStat.setText(mm));
        }).start();
    }

    private static String sha256(File f) {
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            try (InputStream in = new java.io.FileInputStream(f)) {
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            StringBuilder hx = new StringBuilder();
            for (byte x : md.digest()) hx.append(String.format("%02x", x));
            return hx.toString();
        } catch (Exception e) { return null; }
    }

    private boolean canOverlay() { return android.provider.Settings.canDrawOverlays(this); }
    private void openOverlaySettings() {
        Intent i = new Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
        startActivity(i);
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private void say(String s) { ui.post(() -> status.setText(s)); }
    private void prog(int v) { ui.post(() -> { bar.setVisibility(View.VISIBLE); bar.setProgress(v); }); }

    private boolean carromInstalled() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(REAL_PKG, 0);
            return pi != null;
        } catch (Exception e) { return false; }
    }

    private void onLaunch() {
        if (busy) return;
        if (!canOverlay()) { openOverlaySettings(); return; }
        if (!verified) { pendingLaunch = true; keys.showLogin(); return; }
        if (!carromInstalled()) {
            new AlertDialog.Builder(this)
                .setTitle("Carrom Pool not found")
                .setMessage("Please download Carrom Pool from the Play Store first, then come back and tap Launch.")
                .setPositiveButton("Open Play Store", (d, w) -> {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + REAL_PKG))); }
                    catch (Exception e) { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PLAY_URL))); }
                })
                .setNegativeButton("Cancel", null)
                .show();
            return;
        }
        busy = true;
        launch.setEnabled(false);
        new Thread(() -> {
            try {
                final String pkg = prepareAndInstall();
                setMarker(true);
                say("Starting Carrom...");
                // a leftover game process from the last run makes the next launch hang on the splash: clear it first
                try {
                    BlackBoxCore.get().stopPackage(pkg, USER);
                    Thread.sleep(900);
                } catch (Throwable ignored) {}
                ui.post(() -> {
                    try {
                        boolean ok = BlackBoxCore.get().launchApk(pkg, USER);
                        if (!ok) say("Could not start Carrom. Tap Launch again.");
                        else { bar.setVisibility(View.GONE); say("Ready"); }
                    } catch (Throwable t) { say("Launch error: " + t); }
                });
            } catch (Throwable t) {
                say("Error: " + t.getMessage()); Log.e("MazLauncher", "fail", t);
            } finally {
                busy = false;
                ui.post(() -> launch.setEnabled(true));
            }
        }).start();
    }

    // ---- payload: downloaded once from the GitHub release, then reused ----
    private String prepareAndInstall() throws Exception {
        File dir = new File(getFilesDir(), "payload");
        dir.mkdirs();
        File apk = new File(dir, "carrom.apk");
        File extra = new File(dir, "extra");
        SharedPreferences sp = getSharedPreferences("maz", MODE_PRIVATE);
        String known = sp.getString("pkg", null);
        String url = null;
        try { url = findAssetUrl(); } catch (Exception e) { if (known == null) throw e; }
        boolean fresh = url != null && !assetId.equals(sp.getString("asset", ""));
        if (known != null && !fresh && !apk.exists() && BlackBoxCore.get().isInstalled(known, USER)) {
            return known;
        }
        if (fresh) { apk.delete(); }

        if (!apk.exists()) {
            if (url == null) throw new Exception("No internet / release not reachable");
            say("Downloading Carrom files...");
            File dl = new File(dir, "download.tmp");
            download(url, dl);
            say("Preparing...");
            deleteRec(extra);
            extra.mkdirs();
            if (isZip(dl)) {
                File best = null;
                try (ZipFile zf = new ZipFile(dl)) {
                    Enumeration<? extends ZipEntry> en = zf.entries();
                    while (en.hasMoreElements()) {
                        ZipEntry e = en.nextElement();
                        if (e.isDirectory()) continue;
                        String name = new File(e.getName()).getName();
                        String low = name.toLowerCase();
                        File out = null;
                        if (low.endsWith(".apk")) out = new File(dir, "cand_" + name);
                        
                        if (out == null) continue;
                        try (InputStream in = zf.getInputStream(e); OutputStream os = new FileOutputStream(out)) {
                            copy(in, os);
                        }
                        if (low.endsWith(".apk") && (best == null || out.length() > best.length())) best = out;
                    }
                }
                if (best == null) { dl.delete(); throw new Exception("No APK found inside the downloaded zip"); }
                if (!best.renameTo(apk)) throw new Exception("Could not store APK");
                File[] all = dir.listFiles();
                if (all != null) for (File f : all) if (f.getName().startsWith("cand_")) f.delete();
                dl.delete();
            } else {
                if (!dl.renameTo(apk)) throw new Exception("Could not store APK");
            }
            sp.edit().putBoolean("needInstall", true).apply();
        }

        PackageInfo pi = getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), 0);
        if (pi == null) { apk.delete(); throw new Exception("Downloaded APK is invalid, tap Launch again"); }
        String pkg = pi.packageName;

        boolean installed = BlackBoxCore.get().isInstalled(pkg, USER);
        if (!installed || sp.getBoolean("needInstall", false)) {
            say("Installing into MAZ space...");
            if (installed) BlackBoxCore.get().uninstallPackageAsUser(pkg, USER);
            InstallResult r = BlackBoxCore.get().installPackageAsUser(apk, USER);
            if (!r.success) throw new Exception("Install failed: " + r.msg);
            sp.edit().putBoolean("needInstall", false).apply();
        }

        sp.edit().putString("pkg", pkg).putString("asset", assetId).apply();
        apk.delete();   // the virtual space keeps its own copy: don't store the game twice
        return pkg;
    }

    private String findAssetUrl() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(RELEASE_API).openConnection();
        c.setRequestProperty("Accept", "application/vnd.github+json");
        c.setRequestProperty("User-Agent", "MazCarrom");
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        if (c.getResponseCode() != 200) throw new Exception("Release not reachable (" + c.getResponseCode() + ")");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        try (InputStream in = c.getInputStream()) { copy(in, bo); }
        JSONArray assets = new JSONObject(bo.toString("UTF-8")).getJSONArray("assets");
        JSONObject pick = null, zipA = null, anyA = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.getJSONObject(i);
            String n = a.getString("name").toLowerCase();
            if (n.endsWith(".apk")) { pick = a; break; }
            if (n.endsWith(".zip") && zipA == null && !n.startsWith("source")) zipA = a;
            if (anyA == null) anyA = a;
        }
        if (pick == null) pick = zipA != null ? zipA : anyA;
        if (pick != null) {
            assetId = pick.optString("id") + ":" + pick.optString("updated_at") + ":" + pick.optString("size");
            String dg = pick.optString("digest", "");
            expectSha = dg.startsWith("sha256:") ? dg.substring(7) : null;
            return pick.getString("browser_download_url");
        }
        throw new Exception("No file found in the Carrom release");
    }

    private void download(String url, File out) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "MazCarrom");
        c.setConnectTimeout(15000); c.setReadTimeout(30000);
        if (c.getResponseCode() != 200) throw new Exception("Download failed (" + c.getResponseCode() + ")");
        long total = c.getContentLengthLong();
        long got = 0; int last = -1;
        java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
        try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n); md.update(buf, 0, n); got += n;
                if (total > 0) {
                    int pc = (int) (got * 100 / total);
                    if (pc != last) { last = pc; prog(pc); say("Downloading... " + pc + "%"); }
                }
            }
        }
        StringBuilder hx = new StringBuilder();
        for (byte x : md.digest()) hx.append(String.format("%02x", x));
        if (expectSha != null && !hx.toString().equalsIgnoreCase(expectSha)) { out.delete(); throw new Exception("Downloaded file does not match (sha256)"); }
    }

    private static boolean isZip(File f) throws Exception {
        try (InputStream in = new java.io.FileInputStream(f)) { if (!(in.read() == 'P' && in.read() == 'K')) return false; }
        // an APK is a zip too: only treat it as a wrapper zip when it has no AndroidManifest.xml
        try (ZipFile zf = new ZipFile(f)) { return zf.getEntry("AndroidManifest.xml") == null; }
    }
    private static void copy(InputStream in, OutputStream os) throws Exception {
        byte[] buf = new byte[65536]; int n;
        while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
    }
    private static void deleteRec(File f) {
        File[] k = f.listFiles();
        if (k != null) for (File c : k) deleteRec(c);
        f.delete();
    }
}
