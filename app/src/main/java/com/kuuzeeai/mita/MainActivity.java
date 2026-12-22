package com.kuuzeeai.mita;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;

public class MainActivity extends Activity {
    private WebView web;
    private ValueCallback<Uri[]> respuesta;

    @Override protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (respuesta != null) respuesta.onReceiveValue(null);
                respuesta = cb;
                try {
                    startActivityForResult(p.createIntent(), 1);
                } catch (Exception e) {
                    respuesta = null;
                    return false;
                }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onActivityResult(int codigo, int resultado, Intent datos) {
        if (codigo == 1 && respuesta != null) {
            respuesta.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultado, datos));
            respuesta = null;
        }
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("cerrar()", r -> { if (!"true".equals(r)) finish(); });
    }
}
