package com.adnanworld.gloriouspurpose;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Build;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.JsResult;
import android.webkit.JsPromptResult;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import android.graphics.pdf.PdfDocument;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Color;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView webView;
    private MediaPlayer lockMusicPlayer;
    private boolean lockMusicEnabled = true;
    private boolean lockWasUnlocked = false;
    private boolean musicPreparing = false;
    private TextToSpeech tts;
        private static final int CREATE_BACKUP_REQUEST = 42;
    private static final int OPEN_BACKUP_REQUEST = 43;
    private String pendingBackupJson;
    private String pendingPdfText;
    private ValueCallback<Uri[]> filePathCallback;
        
    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        startLockMusicInternal();
        DailyNotificationReceiver.createChannel(this);
        DailyNotificationReceiver.schedule(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 45);
        }
        webView = new WebView(this);
        setContentView(webView);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        // The app loads trusted packaged assets only; never allow file-origin pages to
        // fetch arbitrary local files or make cross-origin requests through the bridge.
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(true);
        }
        settings.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Glorious Purpose")
                    .setMessage(message).setPositiveButton(android.R.string.ok, (d, w) -> result.confirm())
                    .setOnCancelListener(d -> result.cancel()).show();
                return true;
            }
            @Override public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                new AlertDialog.Builder(MainActivity.this).setTitle("Glorious Purpose")
                    .setMessage(message).setPositiveButton(android.R.string.ok, (d, w) -> result.confirm())
                    .setNegativeButton(android.R.string.cancel, (d, w) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel()).show();
                return true;
            }
            @Override public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
                final android.widget.EditText input = new android.widget.EditText(MainActivity.this);
                input.setSingleLine(true);
                input.setText(defaultValue == null ? "" : defaultValue);
                new AlertDialog.Builder(MainActivity.this).setTitle("Glorious Purpose")
                    .setMessage(message).setView(input)
                    .setPositiveButton(android.R.string.ok, (d, w) -> result.confirm(input.getText().toString()))
                    .setNegativeButton(android.R.string.cancel, (d, w) -> result.cancel())
                    .setOnCancelListener(d -> result.cancel()).show();
                return true;
            }
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/json");
                try { startActivityForResult(intent, OPEN_BACKUP_REQUEST); }
                catch (Exception e) { filePathCallback = null; callback.onReceiveValue(null); Toast.makeText(MainActivity.this, "Unable to open file picker", Toast.LENGTH_SHORT).show(); }
                return true;
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            private boolean handleNavigation(String url) {
                if (url == null) return true;
                if (url.startsWith("file:///android_asset/")) return false;
                Uri uri = Uri.parse(url);
                String scheme = uri.getScheme();
                if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                    catch (Exception e) { Toast.makeText(MainActivity.this, "No browser available for this link", Toast.LENGTH_SHORT).show(); }
                    return true;
                }
                return true; // Block unknown schemes inside the app WebView.
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, android.webkit.WebResourceRequest request) {
                return handleNavigation(request.getUrl().toString());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleNavigation(url);
            }
        });
        webView.addJavascriptInterface(new AndroidBridge(), "GloriousPurposeAndroid");
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS && tts != null) tts.setLanguage(Locale.getDefault());
        });
        webView.loadUrl("file:///android_asset/index.html");
    }

    private void startLockMusicInternal() {
        if (lockWasUnlocked || !lockMusicEnabled) return;
        try {
            if (lockMusicPlayer == null) {
                android.content.res.AssetFileDescriptor afd = getAssets().openFd("tva_theme.mp3");
                lockMusicPlayer = new MediaPlayer();
                lockMusicPlayer.setAudioAttributes(new android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
                lockMusicPlayer.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
                afd.close();
                lockMusicPlayer.setLooping(true);
                lockMusicPlayer.setOnErrorListener((mp, what, extra) -> { releaseLockMusic(); return true; });
                lockMusicPlayer.setOnPreparedListener(mp -> {
                    musicPreparing = false;
                    if (!lockWasUnlocked && lockMusicEnabled && !isFinishing()) {
                        try { if (!mp.isPlaying()) mp.start(); } catch (IllegalStateException ignored) {}
                    }
                });
                musicPreparing = true;
                lockMusicPlayer.prepareAsync();
                return;
            }
            if (!musicPreparing && !lockMusicPlayer.isPlaying()) lockMusicPlayer.start();
        } catch (Exception e) {
            releaseLockMusic();
            android.util.Log.w("GloriousPurpose", "Could not start TVA lock music", e);
        }
    }

    private void releaseLockMusic() {
        musicPreparing = false;
        if (lockMusicPlayer != null) {
            try { if (lockMusicPlayer.isPlaying()) lockMusicPlayer.stop(); } catch (Exception ignored) {}
            try { lockMusicPlayer.release(); } catch (Exception ignored) {}
            lockMusicPlayer = null;
        }
    }

    @Override protected void onPause() {
        if (lockMusicPlayer != null && lockMusicPlayer.isPlaying()) {
            try { lockMusicPlayer.pause(); } catch (Exception ignored) {}
        }
        super.onPause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!lockWasUnlocked && lockMusicEnabled) startLockMusicInternal();
    }

    private class AndroidBridge {
        @JavascriptInterface public void startLockMusic() {
            runOnUiThread(() -> {
                if (lockWasUnlocked) return;
                lockMusicEnabled = true;
                startLockMusicInternal();
            });
        }
        @JavascriptInterface public void pauseLockMusic() {
            runOnUiThread(() -> {
                lockMusicEnabled = false;
                if (lockMusicPlayer != null && lockMusicPlayer.isPlaying()) lockMusicPlayer.pause();
            });
        }
        @JavascriptInterface public void stopLockMusic() {
            runOnUiThread(() -> {
                lockWasUnlocked = true;
                lockMusicEnabled = false;
                releaseLockMusic();
            });
        }
        @JavascriptInterface public void speak(String text) {
            runOnUiThread(() -> {
                if (tts != null) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "glorious_purpose_speech");
            });
        }
        @JavascriptInterface public void saveBackup(String json, String filename) {
            runOnUiThread(() -> {
                pendingBackupJson = json;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/json");
                intent.putExtra(Intent.EXTRA_TITLE, filename == null || filename.trim().isEmpty() ? "Glorious-Purpose-Backup.json" : filename);
                try { startActivityForResult(intent, CREATE_BACKUP_REQUEST); }
                catch (Exception e) { pendingBackupJson = null; Toast.makeText(MainActivity.this, "Could not open Android save dialog", Toast.LENGTH_LONG).show(); }
            });
        }

        @JavascriptInterface public void savePdf(String title, String content) {
            runOnUiThread(() -> {
                pendingPdfText = content == null ? "" : content;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("application/pdf");
                String safeTitle = (title == null || title.trim().isEmpty()) ? "Glorious-Purpose-Export" : title.trim();
                if (!safeTitle.toLowerCase(Locale.ROOT).endsWith(".pdf")) safeTitle += ".pdf";
                intent.putExtra(Intent.EXTRA_TITLE, safeTitle);
                try { startActivityForResult(intent, 46); }
                catch (Exception e) { pendingPdfText = null; Toast.makeText(MainActivity.this, "Could not open PDF save dialog", Toast.LENGTH_LONG).show(); }
            });
        }

        @JavascriptInterface public void setDailyNotification(String hourText, String minuteText, String message) {
            runOnUiThread(() -> {
                try {
                    int hour = Integer.parseInt(hourText);
                    int minute = Integer.parseInt(minuteText);
                    if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                        Toast.makeText(MainActivity.this, "Choose a valid notification time", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String safeMessage = message == null ? "" : message.trim();
                    if (safeMessage.isEmpty()) safeMessage = "Glorious Purpose: Keep your promise to yourself. Build discipline, serve people, and become the man you need to be.";
                    if (safeMessage.length() > 220) safeMessage = safeMessage.substring(0, 220);
                    android.content.SharedPreferences prefs = getSharedPreferences(DailyNotificationReceiver.PREFS, MODE_PRIVATE);
                    prefs.edit()
                        .putBoolean(DailyNotificationReceiver.KEY_ENABLED, true)
                        .putInt(DailyNotificationReceiver.KEY_HOUR, hour)
                        .putInt(DailyNotificationReceiver.KEY_MINUTE, minute)
                        .putString(DailyNotificationReceiver.KEY_MESSAGE, safeMessage)
                        .apply();
                    DailyNotificationReceiver.createChannel(MainActivity.this);
                    DailyNotificationReceiver.schedule(MainActivity.this);
                    android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                    if (nm != null && !nm.areNotificationsEnabled()) {
                        Toast.makeText(MainActivity.this, "Saved, but notifications are blocked. Enable notifications for Glorious Purpose in Android Settings.", Toast.LENGTH_LONG).show();
                    } else {
                        Toast.makeText(MainActivity.this, String.format(Locale.getDefault(), "Daily Glorious Purpose reminder set for %02d:%02d using your default notification sound.", hour, minute), Toast.LENGTH_LONG).show();
                    }
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Could not schedule daily notification", Toast.LENGTH_LONG).show();
                }
            });
        }

        @JavascriptInterface public String getDailyNotificationSettings() {
            android.content.SharedPreferences prefs = getSharedPreferences(DailyNotificationReceiver.PREFS, MODE_PRIVATE);
            try {
                JSONObject result = new JSONObject();
                result.put("enabled", prefs.getBoolean(DailyNotificationReceiver.KEY_ENABLED, false));
                result.put("hour", prefs.getInt(DailyNotificationReceiver.KEY_HOUR, 21));
                result.put("minute", prefs.getInt(DailyNotificationReceiver.KEY_MINUTE, 0));
                result.put("message", prefs.getString(DailyNotificationReceiver.KEY_MESSAGE,
                    "Glorious Purpose: Keep your promise to yourself. Build discipline, serve people, and become the man you need to be."));
                return result.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface public void cancelDailyNotification() {
            runOnUiThread(() -> {
                getSharedPreferences(DailyNotificationReceiver.PREFS, MODE_PRIVATE).edit()
                    .putBoolean(DailyNotificationReceiver.KEY_ENABLED, false).apply();
                DailyNotificationReceiver.cancel(MainActivity.this);
                Toast.makeText(MainActivity.this, "Daily Glorious Purpose reminder turned off", Toast.LENGTH_SHORT).show();
            });
        }

        @JavascriptInterface public void scheduleReminder(String id, String title, String message, String atMillis, String repeat) {
            try {
                String safeId = id == null ? "" : id.replaceAll("[^A-Za-z0-9_-]", "_");
                if (safeId.isEmpty() || safeId.length() > 100) throw new IllegalArgumentException("Invalid reminder ID");
                long at = Long.parseLong(atMillis);
                if (at <= System.currentTimeMillis()) throw new IllegalArgumentException("Choose a future time");
                ReminderReceiver.schedule(MainActivity.this, safeId, title, message, at, repeat);
                android.app.NotificationManager nm = (android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                if (nm != null && !nm.areNotificationsEnabled()) {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Reminder saved, but Android notifications are disabled.", Toast.LENGTH_LONG).show());
                } else {
                    runOnUiThread(() -> Toast.makeText(MainActivity.this, "Reminder scheduled.", Toast.LENGTH_SHORT).show());
                }
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "Could not schedule reminder: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }

        @JavascriptInterface public void cancelReminder(String id) {
            String safeId = id == null ? "" : id.replaceAll("[^A-Za-z0-9_-]", "_");
            if (!safeId.isEmpty()) ReminderReceiver.cancel(MainActivity.this, safeId);
        }

    }

    private void writeSimplePdf(OutputStream output, String content) throws Exception {
        final int pageW = 595, pageH = 842, left = 52, right = 52, top = 58, bottom = 54;
        PdfDocument pdf = new PdfDocument();
        Paint body = new Paint(Paint.ANTI_ALIAS_FLAG); body.setColor(Color.rgb(35, 42, 52)); body.setTextSize(11f); body.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        Paint heading = new Paint(Paint.ANTI_ALIAS_FLAG); heading.setColor(Color.rgb(126, 91, 25)); heading.setTextSize(16f); heading.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        Paint brand = new Paint(Paint.ANTI_ALIAS_FLAG); brand.setColor(Color.rgb(25, 38, 51)); brand.setTextSize(21f); brand.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        Paint meta = new Paint(Paint.ANTI_ALIAS_FLAG); meta.setColor(Color.rgb(105, 115, 128)); meta.setTextSize(8.5f);
        Paint rule = new Paint(Paint.ANTI_ALIAS_FLAG); rule.setColor(Color.rgb(190, 151, 58)); rule.setStrokeWidth(2f);
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        String source = content == null ? "" : content.replace("\r", "");
        for (String paragraph : source.split("\n", -1)) {
            String line = paragraph.trim();
            if (line.isEmpty()) { lines.add(""); continue; }
            boolean isHeading = line.startsWith("# ") || line.startsWith("## ") || line.startsWith("### ");
            if (isHeading) { lines.add("\u0001" + line.replaceFirst("^#+\\s*", "")); continue; }
            if (line.startsWith("- ") || line.startsWith("* ")) line = "• " + line.substring(2);
            StringBuilder current = new StringBuilder();
            for (String word : line.split("\\s+")) {
                String candidate = current.length() == 0 ? word : current + " " + word;
                if (body.measureText(candidate) > pageW - left - right && current.length() > 0) { lines.add(current.toString()); current.setLength(0); current.append(word); }
                else { if (current.length() > 0) current.append(' '); current.append(word); }
            }
            if (current.length() > 0) lines.add(current.toString());
        }
        int index = 0, pageNo = 0;
        try {
            while (index < lines.size() || pageNo == 0) {
                pageNo++;
                PdfDocument.PageInfo info = new PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create();
                PdfDocument.Page page = pdf.startPage(info); Canvas canvas = page.getCanvas();
                canvas.drawText("GLORIOUS PURPOSE", left, 42, brand);
                canvas.drawText("GLORIOUS PURPOSE · PERSONAL RECORD", left, 56, meta);
                canvas.drawLine(left, 68, pageW - right, 68, rule);
                int y = top + 34; int lineH = 18;
                while (index < lines.size() && y < pageH - bottom) {
                    String item = lines.get(index++);
                    if (item.startsWith("\u0001")) { y += 8; canvas.drawText(item.substring(1), left, y, heading); y += 23; }
                    else if (item.isEmpty()) y += 9;
                    else { canvas.drawText(item, left, y, body); y += lineH; }
                }
                canvas.drawLine(left, pageH - 38, pageW - right, pageH - 38, rule);
                canvas.drawText("Prepared from your Glorious Purpose records", left, pageH - 22, meta);
                canvas.drawText("Page " + pageNo, pageW - right - 35, pageH - 22, meta);
                pdf.finishPage(page);
            }
            pdf.writeTo(output); output.flush();
        } finally { pdf.close(); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == CREATE_BACKUP_REQUEST) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingBackupJson != null) {
                try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                    if (out == null) throw new IllegalStateException("Unable to open selected destination");
                    out.write(pendingBackupJson.getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    Toast.makeText(this, "Backup saved successfully", Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(this, "Backup could not be saved: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, "Backup save cancelled", Toast.LENGTH_SHORT).show();
            }
            pendingBackupJson = null;
        } else if (requestCode == 46) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null && pendingPdfText != null) {
                try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                    if (out == null) throw new IllegalStateException("Unable to open selected destination");
                    writeSimplePdf(out, pendingPdfText);
                    Toast.makeText(this, "PDF saved successfully", Toast.LENGTH_LONG).show();
                } catch (Exception e) {
                    Toast.makeText(this, "PDF could not be saved: " + e.getMessage(), Toast.LENGTH_LONG).show();
                }
            } else {
                Toast.makeText(this, "PDF export cancelled", Toast.LENGTH_SHORT).show();
            }
            pendingPdfText = null;
        } else if (requestCode == OPEN_BACKUP_REQUEST) {
            if (filePathCallback != null) {
                Uri[] result = resultCode == RESULT_OK && data != null && data.getData() != null ? new Uri[]{data.getData()} : null;
                filePathCallback.onReceiveValue(result);
                filePathCallback = null;
            }
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 45 && (grantResults.length == 0 || grantResults[0] != PackageManager.PERMISSION_GRANTED)) {
            Toast.makeText(this, "Notifications are disabled. Enable them in Android Settings to receive reminders.", Toast.LENGTH_LONG).show();
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        releaseLockMusic();
        if (filePathCallback != null) { filePathCallback.onReceiveValue(null); filePathCallback = null; }
        if (tts != null) { tts.stop(); tts.shutdown(); }
        if (webView != null) webView.destroy();
        super.onDestroy();
    }
}
