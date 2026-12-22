package com.dhanush.music;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.ServiceConnection;
import android.net.Uri;
import android.os.Bundle;
import android.os.IBinder;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQUEST_AUDIO = 1001;

    private final ArrayList<Uri> songUris = new ArrayList<>();
    private final ArrayList<String> songNames = new ArrayList<>();

    private MusicService musicService;
    private boolean bound = false;
    private int currentIndex = -1;

    private TextView nowPlaying;
    private TextView timeLabel;
    private Button playButton;
    private SeekBar seekBar;
    private ArrayAdapter<String> adapter;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            MusicService.LocalBinder localBinder = (MusicService.LocalBinder) binder;
            musicService = localBinder.getService();
            bound = true;
            updatePlayButton();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            bound = false;
            musicService = null;
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        buildScreen();

        Intent serviceIntent = new Intent(this, MusicService.class);
        startService(serviceIntent);
        bindService(serviceIntent, connection, BIND_AUTO_CREATE);
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(20));
        root.setBackgroundColor(0xFF101014);

        TextView heading = new TextView(this);
        heading.setText("Dhanush Music");
        heading.setTextColor(0xFFFFFFFF);
        heading.setTextSize(27);
        heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, dp(8), 0, dp(18));
        root.addView(heading, matchWrap());

        Button addButton = new Button(this);
        addButton.setText("＋  Add music");
        root.addView(addButton, matchWrap());
        addButton.setOnClickListener(v -> chooseAudio());

        nowPlaying = new TextView(this);
        nowPlaying.setText("Choose a song to start listening");
        nowPlaying.setTextColor(0xFFECECEC);
        nowPlaying.setTextSize(16);
        nowPlaying.setGravity(Gravity.CENTER);
        nowPlaying.setPadding(0, dp(24), 0, dp(10));
        root.addView(nowPlaying, matchWrap());

        seekBar = new SeekBar(this);
        root.addView(seekBar, matchWrap());
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && bound && musicService != null) {
                    timeLabel.setText(formatTime(progress) + " / " +
                            formatTime(musicService.getDuration()));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) {
                if (bound && musicService != null) musicService.seekTo(bar.getProgress());
            }
        });

        timeLabel = new TextView(this);
        timeLabel.setTextColor(0xFFBBBBBB);
        timeLabel.setGravity(Gravity.CENTER);
        timeLabel.setText("00:00 / 00:00");
        root.addView(timeLabel, matchWrap());

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER);
        controls.setOrientation(LinearLayout.HORIZONTAL);

        Button previousButton = new Button(this);
        previousButton.setText("Previous");
        controls.addView(previousButton);
        previousButton.setOnClickListener(v -> playAt(currentIndex - 1));

        playButton = new Button(this);
        playButton.setText("Play");
        controls.addView(playButton);
        playButton.setOnClickListener(v -> togglePlayback());

        Button nextButton = new Button(this);
        nextButton.setText("Next");
        controls.addView(nextButton);
        nextButton.setOnClickListener(v -> playAt(currentIndex + 1));
        root.addView(controls, matchWrap());

        TextView listTitle = new TextView(this);
        listTitle.setText("Your songs");
        listTitle.setTextColor(0xFFFFFFFF);
        listTitle.setTextSize(18);
        listTitle.setPadding(0, dp(20), 0, dp(8));
        root.addView(listTitle, matchWrap());

        ListView listView = new ListView(this);
        adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, songNames);
        listView.setAdapter(adapter);
        root.addView(listView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        listView.setOnItemClickListener((parent, view, position, id) -> playAt(position));

        setContentView(root);
    }

    private void chooseAudio() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("audio/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(intent, REQUEST_AUDIO);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_AUDIO || resultCode != RESULT_OK || data == null) return;

        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) {
                addSong(data.getClipData().getItemAt(i).getUri(), data);
            }
        } else if (data.getData() != null) {
            addSong(data.getData(), data);
        }
    }

    private void addSong(Uri uri, Intent result) {
        try {
            getContentResolver().takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) { }

        if (songUris.contains(uri)) return;
        songUris.add(uri);
        String name = uri.getLastPathSegment();
        if (name == null || name.trim().isEmpty()) name = "Audio " + songUris.size();
        songNames.add(name);
        adapter.notifyDataSetChanged();
    }

    private void playAt(int index) {
        if (!bound || musicService == null) {
            Toast.makeText(this, "Player is starting. Try again.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (index < 0 || index >= songUris.size()) return;

        currentIndex = index;
        musicService.play(songUris.get(index));
        nowPlaying.setText(songNames.get(index));
        updatePlayButton();
    }

    private void togglePlayback() {
        if (!bound || musicService == null) return;
        if (currentIndex < 0) {
            if (!songUris.isEmpty()) playAt(0);
            else chooseAudio();
            return;
        }
        if (musicService.isPlaying()) musicService.pause();
        else musicService.resume();
        updatePlayButton();
    }

    private void updatePlayButton() {
        if (playButton != null) {
            playButton.setText(bound && musicService != null && musicService.isPlaying()
                    ? "Pause" : "Play");
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        seekBarHandler();
    }

    private void seekBarHandler() {
        seekBar.postDelayed(new Runnable() {
            @Override public void run() {
                if (isFinishing() || seekBar == null) return;
                if (bound && musicService != null && currentIndex >= 0) {
                    int duration = Math.max(0, musicService.getDuration());
                    int position = Math.max(0, musicService.getCurrentPosition());
                    seekBar.setMax(duration);
                    if (!seekBar.isPressed()) seekBar.setProgress(position);
                    timeLabel.setText(formatTime(position) + " / " + formatTime(duration));
                    updatePlayButton();
                }
                seekBar.postDelayed(this, 500);
            }
        }, 500);
    }

    private String formatTime(int milliseconds) {
        int totalSeconds = Math.max(0, milliseconds) / 1000;
        return String.format(Locale.getDefault(), "%02d:%02d",
                totalSeconds / 60, totalSeconds % 60);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    @Override
    protected void onDestroy() {
        if (bound) {
            unbindService(connection);
            bound = false;
        }
        super.onDestroy();
    }
}
