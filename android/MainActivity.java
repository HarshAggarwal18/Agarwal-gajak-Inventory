package in.agarwalgajak.stock;

import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> chooser;
    private String pending;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        android.widget.FrameLayout root = new android.widget.FrameLayout(this);
        root.addView(web);
        setContentView(root);
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets bars = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() |
                    android.view.WindowInsets.Type.displayCutout() |
                    android.view.WindowInsets.Type.ime());
                view.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return insets;
            });
            root.requestApplyInsets();
        }
        WebSettings settings = web.getSettings();
        settings.setDomStorageEnabled(true);
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView w, WebResourceRequest r) {
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (chooser != null) chooser.onReceiveValue(null);
                chooser = cb;
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1);
                return true;
            }
        });
        web.addJavascriptInterface(new Files(), "Android");
        try (InputStream input = getAssets().open("index.html")) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int len;
            while ((len = input.read(buf)) != -1) data.write(buf,0,len);
            web.loadDataWithBaseURL("https://gajak.invalid/", data.toString("UTF-8"), "text/html", "UTF-8", null);
        } catch (IOException e) { throw new IllegalStateException(e); }
    }

    public class Files {
        @JavascriptInterface public void download(String name, String content) {
            runOnUiThread(() -> {
                pending = content;
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(name.endsWith(".csv") ? "text/csv" : "application/json")
                    .putExtra(Intent.EXTRA_TITLE, name), 2);
            });
        }
        @JavascriptInterface public void copy(String text) {
            runOnUiThread(() -> getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("Stock",text)));
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request,result,data);
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri != null && !"content".equals(uri.getScheme())) uri = null;
        if (request == 1 && chooser != null) {
            chooser.onReceiveValue(uri == null ? null : new Uri[]{uri});
            chooser = null;
        }
        if (request == 2 && uri != null && pending != null) {
            try (OutputStream out = getContentResolver().openOutputStream(uri,"wt")) {
                if (out == null) throw new IOException();
                out.write(pending.getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                Toast.makeText(this,"Export failed / सेव नहीं हुआ",Toast.LENGTH_LONG).show();
            }
        }
        pending = null;
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("document.querySelector('dialog').open", open -> {
            if ("true".equals(open)) web.evaluateJavascript("document.querySelector('dialog').close()",null);
            else finish();
        });
    }
}
