package br.com.duboxetv.flowtube;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.widget.EditText;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Button;
import android.widget.ImageView;
import android.os.Handler;
import android.os.Looper;

/**
 * Flow Tube - protótipo Android TV autoral. Não usa bibliotecas ou atualizador do TizenTube.
 * Interface web do serviço pode não funcionar em todos os dispositivos; login e reprodução
 * dependem do site e do WebView instalado pelo fabricante.
 */
public class MainActivity extends Activity {
    private static final String HOME = "https://www.youtube.com/tv";
    private WebView browser;
    private FrameLayout root;
    private View splash;
    private View errorPanel;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        browser = new WebView(this);
        browser.setBackgroundColor(Color.BLACK);
        browser.setFocusable(true);
        browser.setFocusableInTouchMode(true);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        CookieManager.getInstance().setAcceptCookie(true);
        browser.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.startsWith("https://www.youtube.com/") || url.startsWith("https://youtube.com/") ||
                    url.startsWith("https://accounts.google.com/") || url.startsWith("https://m.youtube.com/")) return false;
                // Evita abrir links e esquemas externos sem ação explícita do usuário.
                return true;
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError error) {
                if (req.isForMainFrame()) { hideSplash(); showOffline(); }
            }
            @Override public void onPageFinished(WebView view, String url) { hideSplash(); clearError(); view.requestFocus(); }
        });
        browser.setWebChromeClient(new WebChromeClient() {
            @Override public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customView != null) { callback.onCustomViewHidden(); return; }
                customView=view; customCallback=callback;
                root.addView(view, new FrameLayout.LayoutParams(-1,-1));
                browser.setVisibility(View.GONE);
            }
            @Override public void onHideCustomView() {
                if (customView == null) return;
                root.removeView(customView); customView=null;
                browser.setVisibility(View.VISIBLE);
                if (customCallback != null) { customCallback.onCustomViewHidden(); customCallback=null; }
            }
        });
        root.addView(browser, new FrameLayout.LayoutParams(-1,-1));
        setContentView(root);
        showSplash();
        browser.loadUrl(HOME);
        browser.requestFocus();
    }

    // Splash personalizado: aparece somente durante o carregamento inicial.
    // Sem verificador de versões nem downloads automáticos.
    private void showSplash() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setBackgroundColor(Color.rgb(6, 13, 30));
        int padding = (int)(24 * getResources().getDisplayMetrics().density);
        panel.setPadding(padding, padding, padding, padding);
        ImageView logo = new ImageView(this);
        logo.setImageResource(br.com.duboxetv.flowtube.R.drawable.flow_icon);
        logo.setAdjustViewBounds(true);
        int size = (int)(150 * getResources().getDisplayMetrics().density);
        panel.addView(logo, new LinearLayout.LayoutParams(size, size));
        TextView title = new TextView(this);
        title.setText("FLOW TUBE");
        title.setTextSize(32);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        panel.addView(title);
        TextView credit = new TextView(this);
        credit.setText("Dev. Du Boxe TV");
        credit.setTextSize(18);
        credit.setTextColor(0xFF70BEFF);
        credit.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams creditParams = new LinearLayout.LayoutParams(-2, -2);
        creditParams.topMargin = padding;
        panel.addView(credit, creditParams);
        splash = panel;
        root.addView(splash, new FrameLayout.LayoutParams(-1, -1));
        // Segurança: a tela de carregamento nunca prende o usuário indefinidamente.
        new Handler(Looper.getMainLooper()).postDelayed(this::hideSplash, 8000);
    }

    private void hideSplash() {
        if (splash != null && root != null) {
            root.removeView(splash);
            splash = null;
        }
    }

    private void clearError() {
        if (errorPanel != null && root != null) {
            root.removeView(errorPanel);
            errorPanel = null;
        }
    }

    private void showOffline() {
        clearError();
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(30,30,30,30);
        panel.setBackgroundColor(0xEE101927);
        TextView text = new TextView(this);
        text.setText("Flow Tube — não foi possível carregar o YouTube. Verifique a conexão ou a compatibilidade do WebView.");
        text.setTextColor(Color.WHITE); text.setTextSize(20); text.setGravity(Gravity.CENTER);
        Button retry = new Button(this); retry.setText("Tentar novamente");
        panel.addView(text); panel.addView(retry);
        errorPanel = panel;
        root.addView(panel,new FrameLayout.LayoutParams(-1,-1));
        retry.setOnClickListener(v -> {
            clearError();
            showSplash();
            browser.loadUrl(HOME);
        });
        retry.requestFocus();
    }

    // Menu nativo Flow Tube para controle remoto (sem depender de código TizenTube).
    // MENU/INFO abrem opções acessíveis pelas setas e botão OK.
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN &&
                (event.getKeyCode() == KeyEvent.KEYCODE_MENU ||
                 event.getKeyCode() == KeyEvent.KEYCODE_INFO)) {
            if (event.getRepeatCount() == 0) showQuickMenu();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    private void showQuickMenu() {
        String[] options = {"Início do YouTube", "Recarregar página", "Testar Media3 (URL de vídeo)", "Sobre o Flow Tube", "Sair"};
        new AlertDialog.Builder(this)
                .setTitle("Flow Tube • Dev. Du Boxe TV")
                .setItems(options, (dialog, which) -> {
                    switch (which) {
                        case 0:
                            if (customView != null) onBackPressed();
                            clearError();
                            browser.loadUrl(HOME);
                            browser.requestFocus();
                            break;
                        case 1:
                            if (customView != null) onBackPressed();
                            clearError();
                            browser.reload();
                            browser.requestFocus();
                            break;
                        case 2:
                            showNativePlayerPrompt();
                            break;
                        case 3:
                            new AlertDialog.Builder(this)
                                    .setTitle("Flow Tube")
                                    .setMessage("Versão 0.4.0 de teste\nDev. Du Boxe TV\n\nAplicativo Android TV independente, baseado em WebView. Não possui atualizador automático. A disponibilidade de vídeos e login depende do YouTube e do WebView instalado.")
                                    .setPositiveButton("Fechar", (d, w) -> browser.requestFocus())
                                    .show();
                            break;
                        case 4:
                            finish();
                            break;
                        default: break;
                    }
                })
                .setNegativeButton("Cancelar", (dialog, which) -> browser.requestFocus())
                .show();
    }

    private void showNativePlayerPrompt() {
        EditText urlField = new EditText(this);
        urlField.setSingleLine(true);
        urlField.setHint("https://servidor/video.m3u8");
        urlField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        urlField.setPadding(padding, padding, padding, padding);
        new AlertDialog.Builder(this)
                .setTitle("Flow Tube — teste Media3")
                .setMessage("Cole uma URL HTTPS direta de MP4, HLS (.m3u8) ou DASH (.mpd). Links de páginas do YouTube não são arquivos de vídeo e não funcionam neste motor.")
                .setView(urlField)
                .setPositiveButton("Reproduzir", (dialog, which) -> {
                    String url = urlField.getText().toString().trim();
                    Uri parsed = Uri.parse(url);
                    if (!"https".equalsIgnoreCase(parsed.getScheme()) || parsed.getHost() == null ||
                            parsed.getHost().isEmpty()) {
                        new AlertDialog.Builder(this)
                                .setTitle("URL inválida")
                                .setMessage("Informe uma URL HTTPS completa para o arquivo de vídeo.")
                                .setPositiveButton("OK", null)
                                .show();
                        return;
                    }
                    Intent intent = new Intent(this, NativePlayerActivity.class);
                    intent.setData(parsed);
                    startActivity(intent);
                })
                .setNegativeButton("Cancelar", (dialog, which) -> browser.requestFocus())
                .show();
    }

    @Override public void onBackPressed() {
        if (errorPanel != null) { clearError(); browser.loadUrl(HOME); return; }
        if (customView != null) { root.removeView(customView); customView=null; browser.setVisibility(View.VISIBLE);
            if(customCallback!=null){customCallback.onCustomViewHidden();customCallback=null;} return; }
        if (browser.canGoBack()) browser.goBack(); else super.onBackPressed();
    }
    @Override protected void onPause() { super.onPause(); if(browser!=null) browser.onPause(); }
    @Override protected void onResume() { super.onResume(); if(browser!=null) browser.onResume(); }
    @Override protected void onDestroy() {
        if (browser != null) {
            root.removeView(browser);
            browser.stopLoading();
            browser.destroy();
            browser = null;
        }
        super.onDestroy();
    }
}
