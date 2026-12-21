package de.alex.firehome;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int PICK_APK = 4812;
    private static final int REMOTE_PORT = 8765;
    private WebView web;
    private SharedPreferences prefs;
    private ServerSocket server;
    private Thread serverThread;
    private volatile boolean serverRunning = true;
    private String remotePin;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        prefs = getSharedPreferences("firehome", MODE_PRIVATE);
        remotePin = prefs.getString("remotePin", null);
        if (remotePin == null) {
            remotePin = String.format(Locale.US, "%06d", new SecureRandom().nextInt(1000000));
            prefs.edit().putString("remotePin", remotePin).apply();
        }
        web = new WebView(this);
        web.setBackgroundColor(0xFF071016);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setMediaPlaybackRequiresUserGesture(false);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new Bridge(), "FireHome");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        startRemoteServer();
    }

    private class Bridge {
        @JavascriptInterface public String getApps() { return getAppsJson(); }
        @JavascriptInterface public String getHistory() { return prefs.getString("history", "[]"); }
        @JavascriptInterface public boolean launchApp(String pkg) { return launchPackage(pkg); }
        @JavascriptInterface public void hideApp(String pkg, boolean hide) { prefs.edit().putBoolean("hidden_" + pkg, hide).apply(); }
        @JavascriptInterface public void setProfile(int profile) { prefs.edit().putInt("profile", profile).apply(); }
        @JavascriptInterface public void openApkPicker() { runOnUiThread(() -> {
            try {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/vnd.android.package-archive");
                startActivityForResult(i, PICK_APK);
            } catch (Exception e) { toast("Dateiauswahl ist auf diesem Gerät nicht verfügbar."); }
        }); }
        @JavascriptInterface public String getRemoteUrl() { String ip = getLocalIp(); return ip == null ? "IP nicht gefunden" : "http://" + ip + ":" + REMOTE_PORT + "/remote"; }
        @JavascriptInterface public String getRemotePin() { return remotePin; }
    }

    private String getAppsJson() {
        JSONArray out = new JSONArray();
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN, null);
        query.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> found = pm.queryIntentActivities(query, 0);
        Collections.sort(found, Comparator.comparing(a -> String.valueOf(a.loadLabel(pm)).toLowerCase(Locale.ROOT)));
        for (ResolveInfo ri : found) {
            String pkg = ri.activityInfo.packageName;
            if (pkg.equals(getPackageName())) continue;
            try {
                JSONObject item = new JSONObject();
                String name = String.valueOf(ri.loadLabel(pm));
                item.put("name", name);
                item.put("packageName", pkg);
                item.put("mark", shortMark(name));
                item.put("color", colorFor(pkg));
                item.put("visible", !prefs.getBoolean("hidden_" + pkg, false));
                item.put("installed", true);
                out.put(item);
            } catch (Exception ignored) {}
        }
        return out.toString();
    }

    private String shortMark(String name) {
        String s = name == null ? "TV" : name.trim();
        if (s.length() <= 2) return s;
        String[] parts = s.split("\\s+");
        if (parts.length > 1) return (parts[0].substring(0,1) + parts[1].substring(0,1)).toUpperCase(Locale.ROOT);
        return s.substring(0,2).toUpperCase(Locale.ROOT);
    }
    private String colorFor(String pkg) {
        int[] colors = {0xFF2467A8,0xFF8A3151,0xFF246B66,0xFF6552A0,0xFF8A5B25,0xFF365D82};
        return String.format(Locale.US, "#%06X", colors[(pkg.hashCode() & 0x7fffffff) % colors.length] & 0xFFFFFF);
    }

    private boolean launchPackage(String pkg) {
        if (pkg == null || pkg.length() == 0) return false;
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
            if (launch == null) return false;
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launch);
            recordLaunch(pkg);
            return true;
        } catch (Exception e) { return false; }
    }
    private void recordLaunch(String pkg) {
        try {
            String name = pkg;
            ResolveInfo ri = getPackageManager().resolveActivity(getPackageManager().getLaunchIntentForPackage(pkg), 0);
            if (ri != null) name = String.valueOf(ri.loadLabel(getPackageManager()));
            JSONArray old = new JSONArray(prefs.getString("history", "[]"));
            JSONArray next = new JSONArray();
            JSONObject current = new JSONObject();
            current.put("packageName", pkg); current.put("name", name); current.put("mark", shortMark(name));
            next.put(current);
            for (int i=0; i<old.length() && next.length()<8; i++) {
                JSONObject x = old.optJSONObject(i);
                if (x != null && !pkg.equals(x.optString("packageName"))) next.put(x);
            }
            prefs.edit().putString("history", next.toString()).apply();
        } catch (Exception ignored) {}
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == PICK_APK && resultCode == RESULT_OK && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                Intent install = new Intent(Intent.ACTION_VIEW);
                install.setDataAndType(uri, "application/vnd.android.package-archive");
                install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(install);
            } catch (Exception e) {
                toast("APK-Installer nicht verfügbar. Aktiviere in Fire OS 'Unbekannte Apps installieren' für Fire Home.");
            }
        }
    }

    private void startRemoteServer() {
        serverThread = new Thread(() -> {
            try {
                server = new ServerSocket(REMOTE_PORT);
                while (serverRunning) {
                    Socket client = server.accept();
                    new Thread(() -> handleClient(client)).start();
                }
            } catch (Exception ignored) {}
        }, "FireHome-Remote");
        serverThread.setDaemon(true);
        serverThread.start();
    }

    private void handleClient(Socket socket) {
        try (Socket s = socket) {
            s.setSoTimeout(3500);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            String request = in.readLine();
            if (request == null) return;
            String[] bits = request.split(" ");
            String method = bits.length > 0 ? bits[0] : "GET";
            String target = bits.length > 1 ? bits[1] : "/";
            String line; int contentLength = 0;
            while ((line = in.readLine()) != null && !line.isEmpty()) if (line.toLowerCase(Locale.ROOT).startsWith("content-length:")) contentLength = Integer.parseInt(line.substring(15).trim());
            String body = "";
            if (contentLength > 0) { char[] buf = new char[Math.min(contentLength, 8192)]; int n = in.read(buf); if (n > 0) body = new String(buf,0,n); }
            String path = target.split("\\?",2)[0];
            String query = target.contains("?") ? target.substring(target.indexOf('?')+1) : "";
            if (path.equals("/") || path.equals("/remote")) {
                byte[] html = readAsset("remote.html"); respond(s, 200, "text/html; charset=utf-8", html);
            } else if (path.equals("/api/press") && method.equals("GET")) {
                java.util.Map<String,String> q = parseQuery(query);
                if (!remotePin.equals(q.get("pin"))) { respond(s,403,"application/json","{\"ok\":false,\"error\":\"PIN falsch\"}".getBytes(StandardCharsets.UTF_8)); return; }
                String key = q.get("key");
                runOnUiThread(() -> dispatchRemoteKey(key));
                respond(s,200,"application/json","{\"ok\":true}".getBytes(StandardCharsets.UTF_8));
            } else if (path.equals("/api/info")) {
                respond(s,200,"application/json","{\"name\":\"Fire Home\",\"status\":\"online\"}".getBytes(StandardCharsets.UTF_8));
            } else {
                respond(s,404,"text/plain","Not found".getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {}
    }

    private byte[] readAsset(String name) throws Exception {
        try (InputStream is = getAssets().open(name); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096]; int n; while ((n=is.read(buf))>0) out.write(buf,0,n); return out.toByteArray();
        }
    }
    private void respond(Socket s, int code, String type, byte[] bytes) throws Exception {
        OutputStream out=s.getOutputStream(); String status=code==200?"OK":code==403?"Forbidden":"Not Found";
        String h="HTTP/1.1 "+code+" "+status+"\r\nContent-Type: "+type+"\r\nContent-Length: "+bytes.length+"\r\nConnection: close\r\nCache-Control: no-store\r\nAccess-Control-Allow-Origin: *\r\n\r\n";
        out.write(h.getBytes(StandardCharsets.UTF_8));out.write(bytes);out.flush();
    }
    private java.util.Map<String,String> parseQuery(String query) throws Exception {
        java.util.Map<String,String> map=new java.util.HashMap<>();
        for(String pair:query.split("&")){String[] p=pair.split("=",2);if(p.length==2)map.put(URLDecoder.decode(p[0],"UTF-8"),URLDecoder.decode(p[1],"UTF-8"));}
        return map;
    }
    private void dispatchRemoteKey(String key) {
        if (key == null) return;
        int code;
        switch(key) {
            case "UP": code=KeyEvent.KEYCODE_DPAD_UP; break;
            case "DOWN": code=KeyEvent.KEYCODE_DPAD_DOWN; break;
            case "LEFT": code=KeyEvent.KEYCODE_DPAD_LEFT; break;
            case "RIGHT": code=KeyEvent.KEYCODE_DPAD_RIGHT; break;
            case "OK": code=KeyEvent.KEYCODE_DPAD_CENTER; break;
            case "BACK": code=KeyEvent.KEYCODE_BACK; break;
            case "MENU": if(web!=null) web.evaluateJavascript("openSettings()",null); return;
            case "HOME": if(web!=null) web.evaluateJavascript("closeSettings();window.scrollTo(0,0)",null); return;
            default: return;
        }
        long now=System.currentTimeMillis();
        web.dispatchKeyEvent(new KeyEvent(now,now,KeyEvent.ACTION_DOWN,code,0));
        web.dispatchKeyEvent(new KeyEvent(now,now,KeyEvent.ACTION_UP,code,0));
    }
    private String getLocalIp() {
        try {
            Enumeration<java.net.NetworkInterface> interfaces=NetworkInterface.getNetworkInterfaces();
            while(interfaces.hasMoreElements()) { NetworkInterface ni=interfaces.nextElement(); Enumeration<java.net.InetAddress> addrs=ni.getInetAddresses(); while(addrs.hasMoreElements()) { java.net.InetAddress a=addrs.nextElement(); if(!a.isLoopbackAddress() && a instanceof Inet4Address) return a.getHostAddress(); } }
        } catch(Exception ignored) {}
        return null;
    }
    private void toast(String message) { android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show(); }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if(keyCode==KeyEvent.KEYCODE_MENU || keyCode==KeyEvent.KEYCODE_SETTINGS) { web.evaluateJavascript("openSettings()",null); return true; }
        return super.onKeyDown(keyCode,event);
    }
    @Override protected void onDestroy() {
        serverRunning=false;
        try { if(server!=null) server.close(); } catch(Exception ignored) {}
        if(web!=null) web.destroy();
        super.onDestroy();
    }
}
