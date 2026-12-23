package com.reyanshraw.shipgo;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Non-secret settings. Secrets live in {@link SecureStore}. */
final class Prefs {
    static final int CONSENT_VERSION = 1;

    private static final String FILE = "shipgo_prefs";
    private final SharedPreferences sp;

    Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    // ---- consent ----
    boolean consentAccepted() { return sp.getInt("consent_version", 0) >= CONSENT_VERSION; }
    void setConsentAccepted() { sp.edit().putInt("consent_version", CONSENT_VERSION).apply(); }

    // ---- appearance ----
    /** 0 = follow system, 1 = light, 2 = dark */
    int themeMode() { return sp.getInt("theme_mode", 0); }
    void setThemeMode(int m) { sp.edit().putInt("theme_mode", m).apply(); }
    boolean dynamicColor() { return sp.getBoolean("dynamic_color", false); }
    void setDynamicColor(boolean b) { sp.edit().putBoolean("dynamic_color", b).apply(); }

    boolean backendOk() { return sp.getBoolean("backend_ok", false); }
    void setBackendOk(boolean b) { sp.edit().putBoolean("backend_ok", b).apply(); }

    /** 0 = clean, 1 = friendly */
    int styleMode() { return sp.getInt("style_mode", 0); }
    void setStyleMode(int m) { sp.edit().putInt("style_mode", m).apply(); }

    // ---- security / notifications ----
    boolean biometricLock() { return sp.getBoolean("biometric_lock", false); }
    void setBiometricLock(boolean b) { sp.edit().putBoolean("biometric_lock", b).apply(); }
    boolean notifyJobs() { return sp.getBoolean("notify_jobs", false); }
    void setNotifyJobs(boolean b) { sp.edit().putBoolean("notify_jobs", b).apply(); }

    // ---- other Git hosts (username only; tokens are in SecureStore and Termux) ----
    String hostUser(String host) { return sp.getString("host_" + host, ""); }
    void setHostUser(String host, String user) {
        if (user == null || user.isEmpty()) sp.edit().remove("host_" + host).apply();
        else sp.edit().putString("host_" + host, user).apply();
    }

    // ---- privacy ----
    boolean crashReports() { return sp.getBoolean("crash_reports", false); }
    void setCrashReports(boolean b) { sp.edit().putBoolean("crash_reports", b).apply(); }

    // ---- GitHub OAuth app (client id is public) ----
    String clientId() {
        String v = sp.getString("client_id", "");
        return (v == null || v.isEmpty()) ? BuildConfig.GITHUB_CLIENT_ID : v;
    }
    void setClientId(String v) { sp.edit().putString("client_id", v == null ? "" : v.trim()).apply(); }

    // ---- account (display only) ----
    String loginName() { return sp.getString("login_name", ""); }
    /** "", "oauth", "device", "pat" or "cli" */
    String loginMethod() { return sp.getString("login_method", ""); }
    void setAccount(String login, String method) {
        sp.edit().putString("login_name", login).putString("login_method", method).apply();
    }
    void clearAccount() { sp.edit().remove("login_name").remove("login_method").apply(); }

    // ---- projects ----
    String currentProject() { return sp.getString("current_project", ""); }
    void setCurrentProject(String p) { sp.edit().putString("current_project", p).apply(); }

    List<String> projects() {
        List<String> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(sp.getString("projects", "[]"));
            for (int i = 0; i < a.length(); i++) out.add(a.getString(i));
        } catch (JSONException ignored) {
        }
        return out;
    }

    void setProjects(List<String> names) {
        JSONArray a = new JSONArray();
        for (String n : names) a.put(n);
        sp.edit().putString("projects", a.toString()).apply();
    }

    void addProject(String name) {
        List<String> p = projects();
        if (!p.contains(name)) p.add(name);
        setProjects(p);
        setCurrentProject(name);
    }

    void removeProject(String name) {
        List<String> p = projects();
        p.remove(name);
        setProjects(p);
        if (name.equals(currentProject())) setCurrentProject(p.isEmpty() ? "" : p.get(0));
    }

    // ---- settings backup (never includes secrets or the account) ----
    String exportJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("format", "shipgo-settings-1");
        o.put("theme_mode", themeMode());
        o.put("dynamic_color", dynamicColor());
        o.put("style_mode", styleMode());
        o.put("crash_reports", crashReports());
        o.put("client_id", sp.getString("client_id", ""));
        o.put("current_project", currentProject());
        o.put("projects", new JSONArray(projects()));
        return o.toString(2);
    }

    void importJson(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        if (!"shipgo-settings-1".equals(o.optString("format"))) throw new JSONException("Not a ShipGo settings file");
        setThemeMode(o.optInt("theme_mode", 0));
        setDynamicColor(o.optBoolean("dynamic_color", false));
        setStyleMode(o.optInt("style_mode", 0));
        setCrashReports(o.optBoolean("crash_reports", false));
        setClientId(o.optString("client_id", ""));
        JSONArray a = o.optJSONArray("projects");
        List<String> names = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) names.add(Util.sanitizeName(a.getString(i)));
        setProjects(names);
        setCurrentProject(Util.sanitizeName(o.optString("current_project", "")));
    }

    void clearAll() { sp.edit().clear().apply(); }
}
