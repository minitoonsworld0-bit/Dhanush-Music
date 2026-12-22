package com.dhanush.music;

import android.app.Service;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Binder;
import android.os.IBinder;

import java.io.IOException;

public class MusicService extends Service {
    private final IBinder binder = new LocalBinder();
    private MediaPlayer player;

    public class LocalBinder extends Binder {
        MusicService getService() {
            return MusicService.this;
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    public void play(Uri audioUri) {
        releasePlayer();

        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build());

        try {
            player.setDataSource(getApplicationContext(), audioUri);
            player.setOnPreparedListener(MediaPlayer::start);
            player.setOnCompletionListener(mp -> {
                // Playback has reached the end of this song.
            });
            player.setOnErrorListener((mp, what, extra) -> {
                releasePlayer();
                return true;
            });
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException e) {
            releasePlayer();
        }
    }

    public void pause() {
        if (player != null && player.isPlaying()) player.pause();
    }

    public void resume() {
        if (player != null && !player.isPlaying()) {
            try {
                player.start();
            } catch (IllegalStateException ignored) { }
        }
    }

    public boolean isPlaying() {
        return player != null && player.isPlaying();
    }

    public int getDuration() {
        if (player == null) return 0;
        try { return player.getDuration(); }
        catch (IllegalStateException e) { return 0; }
    }

    public int getCurrentPosition() {
        if (player == null) return 0;
        try { return player.getCurrentPosition(); }
        catch (IllegalStateException e) { return 0; }
    }

    public void seekTo(int milliseconds) {
        if (player == null) return;
        try { player.seekTo(milliseconds); }
        catch (IllegalStateException ignored) { }
    }

    private void releasePlayer() {
        if (player != null) {
            try { player.reset(); } catch (IllegalStateException ignored) { }
            player.release();
            player = null;
        }
    }

    @Override
    public void onDestroy() {
        releasePlayer();
        super.onDestroy();
    }
}
