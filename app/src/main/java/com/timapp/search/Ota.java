package com.timapp.search;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Cap nhat qua GitHub Releases. Khong co lich chay nen: chi tu kiem tra toi da mot lan moi ngay,
 * luc nguoi dung vua dong man hinh tim hoac mo Cai dat. APK chi tai khi nguoi dung bam.
 */
final class Ota {
    enum State { IDLE, CHECKING, LATEST, AVAILABLE, DOWNLOADING, INSTALLING, ERROR }
    interface Listener { void onOta(); }

    private static final class Info { String name, sha, notes; long code; }
    /** Loi co thong bao viet san cho nguoi dung. */
    private static final class Problem extends IOException { Problem(String m) { super(m); } }

    private static final String REPO = "https://github.com/duongtd1502/TimApp/releases/";
    private static final long DAY = 86_400_000L, HOUR = 3_600_000L;
    private static final int MAX_APK = 40 * 1024 * 1024;

    private static final ExecutorService work = Executors.newSingleThreadExecutor();
    private static final Handler main = new Handler(Looper.getMainLooper());

    // Chi doc ghi tren luong chinh
    static State state = State.IDLE;
    static String error = "";
    static int percent;
    private static Info info;
    private static Listener listener;

    private Ota() {}

    static String name() { return info == null ? "" : info.name; }
    static String notes() { return info == null ? "" : info.notes; }
    static boolean auto(Context c) { return Prefs.of(c).getBoolean("otaAuto", true); }
    static boolean busy() {
        return state == State.CHECKING || state == State.DOWNLOADING || state == State.INSTALLING;
    }

    static void listen(Listener l) { listener = l; }
    static void unlisten(Listener l) { if (listener == l) listener = null; }

    static void set(State s) {
        state = s;
        if (listener != null) listener.onOta();
    }

    static void fail(String message) {
        error = message;
        set(State.ERROR);
    }

    static PackageInfo installed(Context c, int flags) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), flags);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Ten ban moi da biet tu lan kiem tra truoc, hoac null. Khong dung mang. */
    static String known(Context c) {
        SharedPreferences p = Prefs.of(c);
        return p.getLong("otaCode", 0) > installed(c, 0).getLongVersionCode() ? p.getString("otaName", null) : null;
    }

    static void maybeCheck(Context c) {
        long since = System.currentTimeMillis() - Prefs.of(c).getLong("otaLast", 0);
        if (auto(c) && !busy() && (since > DAY || since < 0)) check(c, false);
    }

    static void check(Context context, boolean asked) {
        if (busy()) return;
        Context c = context.getApplicationContext();
        set(State.CHECKING);
        work.execute(() -> {
            try {
                Info i = fetch(c);
                boolean newer = i.code > installed(c, 0).getLongVersionCode();
                Prefs.of(c).edit().putLong("otaLast", System.currentTimeMillis())
                        .putLong("otaCode", i.code).putString("otaName", i.name).apply();
                main.post(() -> {
                    info = newer ? i : null;
                    set(newer ? State.AVAILABLE : State.LATEST);
                });
            } catch (Exception e) {
                // Loi khi tu kiem tra: im lang, mot tieng sau moi thu lai
                Prefs.of(c).edit().putLong("otaLast", System.currentTimeMillis() - DAY + HOUR).apply();
                main.post(() -> { if (asked) fail(explain(e)); else set(State.IDLE); });
            }
        });
    }

    static void install(Context context) {
        if (busy() || info == null) return;
        Context c = context.getApplicationContext();
        Info i = info;
        percent = 0;
        set(State.DOWNLOADING);
        work.execute(() -> {
            File apk = new File(c.getCacheDir(), "update.apk");
            try {
                download(i, apk);
                verify(c, i, apk);
                main.post(() -> set(State.INSTALLING));
                commit(c, apk);
            } catch (Exception e) {
                main.post(() -> fail(explain(e)));
            } finally {
                apk.delete();
            }
        });
    }

    /** Quay lai Cai dat ma chua cai xong (vi du bo qua hop thoai): cho bam lai. */
    static void resumed() {
        if (state == State.INSTALLING) set(info != null ? State.AVAILABLE : State.IDLE);
    }

    /** Trinh cai dat bao ve: nguoi dung huy thi cho bam lai. */
    static void installerClosed(boolean cancelled, String message) {
        if (cancelled) set(info != null ? State.AVAILABLE : State.IDLE);
        else fail(message);
    }

    private static String explain(Exception e) {
        return e instanceof Problem ? e.getMessage() : "Không kết nối được, hãy thử lại";
    }

    private static HttpURLConnection open(String address) throws IOException {
        String u = address;
        for (int hop = 0; hop < 6; hop++) {
            URL url = new URL(u);
            if (!"https".equals(url.getProtocol())) throw new Problem("Liên kết không an toàn");
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            con.setInstanceFollowRedirects(false);
            con.setUseCaches(false);
            con.setConnectTimeout(15_000);
            con.setReadTimeout(30_000);
            int status = con.getResponseCode();
            if (status == 200) return con;
            String to = con.getHeaderField("Location");
            con.disconnect();
            if (status == 404) throw new Problem("Chưa có bản phát hành nào");
            if (status < 300 || status >= 400 || to == null) throw new Problem("GitHub báo lỗi " + status);
            u = new URL(url, to).toString();
        }
        throw new Problem("Liên kết tải bị lỗi");
    }

    private static Info fetch(Context c) throws Exception {
        HttpURLConnection con = open(REPO + "latest/download/update.json");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream in = con.getInputStream()) {
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) != -1; ) {
                out.write(b, 0, n);
                if (out.size() > 100_000) throw new Problem("Thông tin bản mới bị lỗi");
            }
        } finally {
            con.disconnect();
        }
        JSONObject j = new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
        Info i = new Info();
        i.name = j.getString("versionName");
        i.code = j.getLong("versionCode");
        i.sha = j.getString("sha256").toLowerCase(Locale.ROOT);
        i.notes = j.optString("notes", "").trim();
        if (!i.name.matches("\\d+\\.\\d+\\.\\d+") || !i.sha.matches("[0-9a-f]{64}")
                || !c.getPackageName().equals(j.getString("packageName"))) {
            throw new Problem("Thông tin bản mới bị lỗi");
        }
        return i;
    }

    private static void download(Info i, File to) throws Exception {
        HttpURLConnection con = open(REPO + "download/v" + i.name + "/TimApp.apk");
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        long size = con.getContentLengthLong(), done = 0;
        int shown = 0;
        try (InputStream in = con.getInputStream(); OutputStream out = new FileOutputStream(to)) {
            byte[] b = new byte[32 * 1024];
            for (int n; (n = in.read(b)) != -1; ) {
                done += n;
                if (done > MAX_APK) throw new Problem("Tệp tải về quá lớn");
                digest.update(b, 0, n);
                out.write(b, 0, n);
                int p = size > 0 ? (int) (done * 100 / size) : 0;
                if (p >= shown + 5) {
                    shown = p;
                    main.post(() -> { percent = p; if (listener != null) listener.onOta(); });
                }
            }
        } finally {
            con.disconnect();
        }
        if (!hex(digest.digest()).equals(i.sha)) throw new Problem("Tệp tải về bị lỗi, hãy thử lại");
    }

    /** Chi cai khi dung app, dung phien ban va cung khoa ky voi ban dang dung. */
    private static void verify(Context c, Info i, File apk) throws Exception {
        PackageInfo mine = installed(c, PackageManager.GET_SIGNING_CERTIFICATES);
        PackageInfo next = c.getPackageManager().getPackageArchiveInfo(
                apk.getPath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (next == null || !c.getPackageName().equals(next.packageName)
                || next.getLongVersionCode() != i.code || i.code <= mine.getLongVersionCode()) {
            throw new Problem("Bản tải về không hợp lệ");
        }
        if (!signers(next).equals(signers(mine))) throw new Problem("Bản mới dùng khóa ký khác, không cài");
    }

    private static Set<String> signers(PackageInfo p) throws Exception {
        if (p.signingInfo == null) throw new Problem("Không đọc được chữ ký");
        Set<String> out = new HashSet<>();
        for (Signature s : p.signingInfo.getApkContentsSigners())
            out.add(hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));
        if (out.isEmpty()) throw new Problem("Không đọc được chữ ký");
        return out;
    }

    private static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder();
        for (byte b : bytes) s.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return s.toString();
    }

    private static void commit(Context c, File apk) throws Exception {
        PackageInstaller installer = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(c.getPackageName());
        params.setSize(apk.length());
        int id = installer.createSession(params);
        try (PackageInstaller.Session s = installer.openSession(id)) {
            try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("base.apk", 0, apk.length())) {
                byte[] b = new byte[64 * 1024];
                for (int n; (n = in.read(b)) != -1; ) out.write(b, 0, n);
                s.fsync(out);
            }
            // He thong can ghi ket qua vao Intent nay nen phai cho phep sua; Intent da chi dich danh receiver
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, InstallReceiver.class), flags).getIntentSender());
        } catch (Exception e) {
            try { installer.abandonSession(id); } catch (RuntimeException ignored) { }
            throw e;
        }
    }
}
