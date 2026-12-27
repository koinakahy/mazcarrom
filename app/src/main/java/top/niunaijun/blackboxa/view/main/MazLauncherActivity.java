package top.niunaijun.blackboxa.view.main;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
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
    private static final String RELEASE_API = "https://api.github.com/repos/koinakahy/leaguefixedstill/releases/tags/Carrom";
    private static final int USER = 0;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView status;
    private ProgressBar bar;
    private Button launch;
    private volatile boolean verified = false;
    private volatile boolean busy = false;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        byte[] logo = null;
        try (InputStream in = getAssets().open("maz_logo.jpg")) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            logo = bo.toByteArray();
        } catch (Exception ignored) {}
        MazAssets.LOGO = logo;

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        int p = dp(24);
        col.setPadding(p, p, p, p);

        ImageView iv = new ImageView(this);
        if (logo != null) {
            Bitmap bm = BitmapFactory.decodeByteArray(logo, 0, logo.length);
            iv.setImageBitmap(bm);
        }
        col.addView(iv, new LinearLayout.LayoutParams(dp(170), dp(170)));

        TextView title = new TextView(this);
        title.setText("MAZ CARROM");
        title.setTextColor(0xFFFF3B1F);
        title.setTextSize(24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        col.addView(title);

        status = new TextView(this);
        status.setTextColor(0xFFF2E9E4);
        status.setTextSize(14);
        status.setGravity(Gravity.CENTER);
        status.setText("Login with your key");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
        sp.topMargin = dp(12);
        col.addView(status, sp);

        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(240), dp(8));
        bp.topMargin = dp(10);
        col.addView(bar, bp);

        launch = new Button(this);
        launch.setText("LAUNCH CARROM");
        launch.setTextColor(Color.WHITE);
        launch.setBackgroundColor(0xFFE50914);
        launch.setEnabled(false);
        launch.setAlpha(0.5f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(240), dp(52));
        lp.topMargin = dp(18);
        col.addView(launch, lp);
        launch.setOnClickListener(v -> onLaunch());

        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        MazKeyOverlay.show(this, new MazKeyOverlay.Listener() {
            @Override public void onVerified(MazKeyAuth.KeyInfo info) {
                verified = true;
                launch.setEnabled(true);
                launch.setAlpha(1f);
                status.setText("Key verified. Ready to launch.");
            }
            @Override public void onExpired() {
                verified = false;
                launch.setEnabled(false);
                launch.setAlpha(0.5f);
                status.setText("Key expired");
            }
        });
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
        if (!verified || busy) return;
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
                String pkg = prepareAndInstall();
                say("Starting Carrom...");
                boolean ok = BlackBoxCore.get().launchApk(pkg, USER);
                if (!ok) say("Could not start Carrom. Try again.");
                else ui.post(() -> bar.setVisibility(View.INVISIBLE));
            } catch (Throwable t) {
                say("Error: " + t.getMessage());
            } finally {
                busy = false;
                ui.post(() -> launch.setEnabled(verified));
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

        if (!apk.exists()) {
            say("Downloading Carrom files (first time only)...");
            String url = findAssetUrl();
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
                        else if (low.endsWith(".so") || low.endsWith(".dex")) out = new File(extra, name);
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

        // hook the MAZ libs into the virtual copy (the real Carrom is never touched)
        say("Applying MAZ mods...");
        File libDir = BEnvironment.getAppLibDir(pkg);
        libDir.mkdirs();
        for (String n : new String[]{"libHwMods.so", "libCrash.so"}) {
            try (InputStream in = getAssets().open("libs/" + n); OutputStream os = new FileOutputStream(new File(libDir, n))) {
                copy(in, os);
            }
        }
        File[] ex = extra.listFiles();
        if (ex != null) for (File f : ex) if (f.getName().endsWith(".so")) {
            try (InputStream in = new java.io.FileInputStream(f); OutputStream os = new FileOutputStream(new File(libDir, f.getName()))) {
                copy(in, os);
            }
        }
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
        String zip = null, any = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.getJSONObject(i);
            String n = a.getString("name").toLowerCase();
            String u = a.getString("browser_download_url");
            if (n.endsWith(".apk")) return u;
            if (n.endsWith(".zip") && zip == null) zip = u;
            if (any == null) any = u;
        }
        if (zip != null) return zip;
        if (any != null) return any;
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
        try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out)) {
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n); got += n;
                if (total > 0) {
                    int pc = (int) (got * 100 / total);
                    if (pc != last) { last = pc; prog(pc); say("Downloading... " + pc + "%"); }
                }
            }
        }
    }

    private static boolean isZip(File f) throws Exception {
        try (InputStream in = new java.io.FileInputStream(f)) { return in.read() == 'P' && in.read() == 'K'; }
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
