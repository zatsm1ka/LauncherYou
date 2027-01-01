package com.zatsm1ka.launcheryou;

import android.accounts.Account;
import android.accounts.AccountManager;
import android.accounts.AuthenticatorException;
import android.accounts.OperationCanceledException;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Saved presets in the user's own Google Drive, in the hidden folder that only this app can open. The launcher never sees a password:
 * the account is chosen in a window of Android, and Google asks for the permission itself. Nobody else gets anything.
 */
final class Cloud {
    /** Only the folder of this app, no other files. */
    private static final String SCOPE = "oauth2:https://www.googleapis.com/auth/drive.appdata";
    private static final String FILES = "https://www.googleapis.com/drive/v3/files", UP = "https://www.googleapis.com/upload/drive/v3/files";
    private static final int LIMIT = 12 * 1024 * 1024;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static boolean busy;

    /** @param error 0 when all went well, @param count presets that were brought or kept */
    interface Told { void done(int error, int count); }

    private Cloud() {}

    static String account(Context c) { return Cfg.state(c).getString("cloud", ""); }

    /** Does this phone know Google accounts at all? */
    static boolean here(Context c) {
        for (android.accounts.AuthenticatorDescription d : AccountManager.get(c).getAuthenticatorTypes()) if (d.type.equals("com.google")) return true;
        return false;
    }

    static Intent choose() { return AccountManager.newChooseAccountIntent(null, null, new String[]{"com.google"}, null, null, null, null); }

    static void account(Context c, String name) { Cfg.state(c).edit().putString("cloud", name).apply(); }

    static void leave(Context c) { Cfg.state(c).edit().remove("cloud").remove("cloudGone").apply(); }

    /** A deleted preset must not come back from the cloud. */
    static void gone(Context c, String file) {
        if (account(c).isEmpty()) return;
        Set<String> all = new HashSet<>(Cfg.state(c).getStringSet("cloudGone", new HashSet<>()));
        all.add(file);
        Cfg.state(c).edit().putStringSet("cloudGone", all).apply();
    }

    /** After a preset was saved or deleted, without a word. */
    static void auto(Context c) { if (!account(c).isEmpty() && Cfg.state(c).getBoolean("cloudAuto", true)) run(null, c.getApplicationContext(), true, (e, n) -> {}); }

    /** @param a may open the question of Google; @param keep also sends what is here, otherwise it only brings */
    static void run(Activity a, Context c, boolean keep, Told told) {
        if (busy) return;
        busy = true;
        final Context all = c.getApplicationContext();
        new Thread(() -> {
            int error = 0, n = 0;
            try {
                n = work(a, all, keep);
            } catch (OperationCanceledException e) {
                error = R.string.cloud_no;
            } catch (AuthenticatorException | Refused e) {
                // this app is not registered at Google with this signature, or the Drive is not switched on there
                Log.w("LauncherYou", "cloud", e);
                error = R.string.cloud_setup;
            } catch (IOException e) {
                Log.i("LauncherYou", "cloud", e);
                error = R.string.cloud_net;
            } catch (JSONException | RuntimeException e) {
                Log.w("LauncherYou", "cloud", e);
                error = R.string.failed;
            }
            final int code = error, count = n;
            UI.post(() -> {
                busy = false;
                told.done(code, count);
            });
        }, "cloud").start();
    }

    private static final class Refused extends Exception {
        Refused(String s) { super(s); }
    }

    private static String token(Activity a, Context c) throws OperationCanceledException, AuthenticatorException, IOException {
        AccountManager m = AccountManager.get(c);
        Account who = new Account(account(c), "com.google");
        Bundle b = (a != null ? m.getAuthToken(who, SCOPE, null, a, null, null) : m.getAuthToken(who, SCOPE, null, false, null, null)).getResult();
        String s = b.getString(AccountManager.KEY_AUTHTOKEN);
        if (s == null) throw new OperationCanceledException("no permission yet");
        return s;
    }

    private static Net.Answer ask(Activity a, Context c, String way, String url, String type, byte[] body) throws OperationCanceledException, AuthenticatorException, IOException, Refused {
        for (int i = 0; ; i++) {
            String t = token(a, c);
            Net.Answer r = Net.ask(way, url, t, type, body, LIMIT);
            if (r.code == 401 && i == 0) {
                // an old key
                AccountManager.get(c).invalidateAuthToken("com.google", t);
                continue;
            }
            if (r.code == 401 || r.code == 403) throw new Refused(r.code + " " + r.text);
            if (r.code >= 400) throw new IOException(r.code + " " + r.text);
            return r;
        }
    }

    private static int work(Activity a, Context c, boolean keep) throws OperationCanceledException, AuthenticatorException, IOException, JSONException, Refused {
        JSONArray found = new JSONObject(ask(a, c, "GET", FILES + "?spaces=appDataFolder&fields=files(id)&orderBy=modifiedTime%20desc&pageSize=1", null, null).text).getJSONArray("files");
        String id = found.length() == 0 ? null : found.getJSONObject(0).getString("id");
        JSONArray there = id == null ? new JSONArray() : new JSONObject(ask(a, c, "GET", FILES + "/" + id + "?alt=media", null, null).text).getJSONArray("presets");
        int n = bring(c, there);
        if (!keep) return n;
        JSONArray all = new JSONArray();
        for (Preset p : Preset.own(c)) {
            if (p.name.equals(Str.s(R.string.p_before))) continue;
            JSONObject o = new JSONObject().put("file", p.file.getName()).put("text", p.write());
            File j = Preset.picture(p.file);
            if (j.exists() && j.length() < 400 * 1024) o.put("picture", Base64.encodeToString(bytes(j), Base64.NO_WRAP));
            all.put(o);
        }
        byte[] body = new JSONObject().put("v", 1).put("presets", all).toString().getBytes("UTF-8");
        if (id != null) ask(a, c, "PATCH", UP + "/" + id + "?uploadType=media", "application/json", body);
        else {
            String line = "launcheryou-" + System.nanoTime(), head = "--" + line + "\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n{\"name\":\"presets.json\",\"parents\":[\"appDataFolder\"]}\r\n--" + line + "\r\nContent-Type: application/json\r\n\r\n";
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            out.write(head.getBytes("UTF-8"));
            out.write(body);
            out.write(("\r\n--" + line + "--\r\n").getBytes("UTF-8"));
            ask(a, c, "POST", UP + "?uploadType=multipart", "multipart/related; boundary=" + line, out.toByteArray());
        }
        // they are gone there too now
        Cfg.state(c).edit().remove("cloudGone").apply();
        return all.length();
    }

    /** Puts what is missing here next to the own presets. */
    private static int bring(Context c, JSONArray there) throws JSONException, IOException {
        Set<String> here = new HashSet<>(), gone = Cfg.state(c).getStringSet("cloudGone", new HashSet<>());
        List<Preset> own = Preset.own(c);
        for (Preset p : own) here.add(p.write());
        int n = 0;
        for (int i = 0; i < there.length() && i < 200; i++) {
            JSONObject o = there.getJSONObject(i);
            String name = o.optString("file"), text = o.optString("text");
            if (!name.matches("[0-9]{1,18}\\.txt") || gone.contains(name) || text.length() > Preset.LIMIT) continue;
            Preset p = Preset.parse(text, null);
            if (p == null || !here.add(p.write())) continue;
            File f = p.keep(c, null, name);
            String j = o.optString("picture");
            if (!j.isEmpty()) try (FileOutputStream out = new FileOutputStream(Preset.picture(f))) {
                out.write(Base64.decode(j, Base64.DEFAULT));
            } catch (IllegalArgumentException e) {
                Log.i("LauncherYou", "cloud picture", e);
            }
            n++;
        }
        return n;
    }

    private static byte[] bytes(File f) throws IOException {
        byte[] b = new byte[(int) f.length()];
        try (java.io.DataInputStream in = new java.io.DataInputStream(new FileInputStream(f))) {
            in.readFully(b);
        }
        return b;
    }
}
