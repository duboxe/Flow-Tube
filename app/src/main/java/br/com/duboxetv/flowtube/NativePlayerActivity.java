package br.com.duboxetv.flowtube;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

/**
 * Motor nativo de teste: reproduz URLs diretas HTTPS (HLS, MPEG-DASH, MP4).
 * Não transforma links/páginas do YouTube em streams, nem extrai URLs protegidas.
 */
public final class NativePlayerActivity extends Activity {
    private ExoPlayer player;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        Uri stream = getIntent().getData();
        if (stream == null || !"https".equalsIgnoreCase(stream.getScheme())) {
            new AlertDialog.Builder(this)
                    .setTitle("Flow Tube — Media3")
                    .setMessage("Informe uma URL HTTPS direta de vídeo, HLS (.m3u8) ou DASH (.mpd).")
                    .setPositiveButton("Voltar", (d, w) -> finish())
                    .setOnCancelListener(d -> finish())
                    .show();
            return;
        }

        PlayerView playerView = new PlayerView(this);
        playerView.setUseController(true);
        playerView.setControllerAutoShow(true);
        playerView.setFocusable(true);
        setContentView(playerView);
        player = new ExoPlayer.Builder(this).build();
        playerView.setPlayer(player);
        player.addListener(new Player.Listener() {
            @Override public void onPlayerError(PlaybackException error) {
                if (isFinishing()) return;
                new AlertDialog.Builder(NativePlayerActivity.this)
                        .setTitle("Flow Tube — erro de reprodução")
                        .setMessage("Não foi possível reproduzir esta URL no Media3. Verifique o formato, a conexão e o acesso ao vídeo.\n\nCódigo: " + error.errorCodeName)
                        .setPositiveButton("Voltar", (d, w) -> finish())
                        .show();
            }
        });
        player.setMediaItem(MediaItem.fromUri(stream));
        player.prepare();
        player.play();
        playerView.requestFocus();
    }

    @Override protected void onPause() {
        if (player != null) player.pause();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (player != null) {
            player.release();
            player = null;
        }
        super.onDestroy();
    }
}
