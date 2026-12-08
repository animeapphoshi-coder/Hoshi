package app.hoshi.anime;

import android.app.PictureInPictureParams;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.util.Rational;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebView;

import androidx.activity.OnBackPressedCallback;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    private boolean videoPlaying = false;

    /** Pantalla completa inmersiva: oculta barra de estado y de navegacion (se muestran al deslizar desde el borde). */
    private void immerse() {
        WindowInsetsControllerCompat c = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        c.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        c.hide(WindowInsetsCompat.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immerse();
    }

    private PictureInPictureParams.Builder pipBuilder() {
        return new PictureInPictureParams.Builder().setAspectRatio(new Rational(16, 9));
    }

    /** Al salir de la app con un video en reproduccion, sigue en una ventana flotante. */
    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (videoPlaying && Build.VERSION.SDK_INT >= 26) {
            try {
                enterPictureInPictureMode(pipBuilder().build());
            } catch (Exception ignored) {
            }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPip, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPip, newConfig);
        try {
            getBridge().getWebView().evaluateJavascript(
                "window.hoshiPip&&window.hoshiPip(" + (isInPip ? "true" : "false") + ")", null);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(Color.parseColor("#0D0E14"));
        getWindow().setNavigationBarColor(Color.parseColor("#0D0E14"));
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setAppearanceLightStatusBars(false);
        bars.setAppearanceLightNavigationBars(false);

        immerse();

        final WebView wv = getBridge().getWebView();
        wv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        wv.setBackgroundColor(Color.parseColor("#0D0E14"));
        wv.addJavascriptInterface(new NativeBridge(), "HoshiNative");

        // Boton atras del telefono: la app decide (cerrar capa, minimizar video, etc.)
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                wv.evaluateJavascript(
                    "(function(){try{return !!(window.hoshiBack&&window.hoshiBack())}catch(e){return false}})()",
                    new ValueCallback<String>() {
                        @Override
                        public void onReceiveValue(String value) {
                            if (!"true".equals(value)) {
                                moveTaskToBack(true);
                            }
                        }
                    });
            }
        });
    }

    /** Funciones nativas que usa la pagina: pantalla completa real con giro a horizontal. */
    public class NativeBridge {
        @JavascriptInterface
        public void setPlaying(final boolean on) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    videoPlaying = on;
                    if (Build.VERSION.SDK_INT >= 31) {
                        try {
                            setPictureInPictureParams(pipBuilder().setAutoEnterEnabled(on).build());
                        } catch (Exception ignored) {
                        }
                    }
                }
            });
        }

        @JavascriptInterface
        public void fullscreen(final boolean on) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    setRequestedOrientation(on
                        ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                    immerse();
                    if (Build.VERSION.SDK_INT >= 28) {
                        WindowManager.LayoutParams lp = getWindow().getAttributes();
                        lp.layoutInDisplayCutoutMode = on
                            ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                            : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
                        getWindow().setAttributes(lp);
                    }
                }
            });
        }
    }
}
