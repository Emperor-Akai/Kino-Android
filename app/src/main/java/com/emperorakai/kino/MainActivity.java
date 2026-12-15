package com.emperorakai.kino;

import android.Manifest;
import android.app.Activity;
import android.content.ContentUris;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQUEST_STORAGE = 41;
    private final ArrayList<Video> videos = new ArrayList<>();
    private ExoPlayer player;
    private PlayerView playerView;
    private TextView nowPlaying;
    private TextView countView;
    private ListView listView;
    private VideoAdapter adapter;

    private static class Video {
        final long id;
        final String title;
        final String folder;
        final long duration;
        final Uri uri;
        Video(long id, String title, String folder, long duration, Uri uri) {
            this.id=id; this.title=title; this.folder=folder; this.duration=duration; this.uri=uri;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16,16,25));
        getWindow().setNavigationBarColor(Color.rgb(16,16,25));
        buildUi();
        if (Build.VERSION.SDK_INT >= 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) {
            loadVideos();
        } else {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, REQUEST_STORAGE);
        }
    }

    private int dp(float value) { return (int)(value * getResources().getDisplayMetrics().density + 0.5f); }

    private TextView label(String text, int size, int color) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextSize(size); t.setTextColor(color);
        return t;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(16,16,25));
        root.setPadding(dp(16), dp(12), dp(16), 0);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label("kino", 29, Color.WHITE);
        brand.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        header.addView(brand, new LinearLayout.LayoutParams(0, dp(48), 1));
        countView = label("LOCAL LIBRARY", 11, Color.rgb(174,158,232));
        header.addView(countView);
        root.addView(header);

        TextView subtitle = label("Your videos, all in one place.", 13, Color.rgb(165,165,181));
        subtitle.setPadding(0, 0, 0, dp(12));
        root.addView(subtitle);

        playerView = new PlayerView(this);
        playerView.setBackgroundColor(Color.BLACK);
        playerView.setUseController(true);
        root.addView(playerView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(218)));

        nowPlaying = label("Choose a video to start watching", 13, Color.WHITE);
        nowPlaying.setSingleLine(true);
        nowPlaying.setPadding(dp(2), dp(12), dp(2), dp(12));
        root.addView(nowPlaying);

        TextView section = label("YOUR LIBRARY", 11, Color.rgb(174,158,232));
        section.setTypeface(Typeface.DEFAULT_BOLD);
        section.setPadding(dp(2), dp(4), 0, dp(8));
        root.addView(section);

        listView = new ListView(this);
        listView.setDivider(new android.graphics.drawable.ColorDrawable(Color.rgb(43,43,58)));
        listView.setDividerHeight(dp(1));
        listView.setBackgroundColor(Color.TRANSPARENT);
        adapter = new VideoAdapter();
        listView.setAdapter(adapter);
        root.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
    }

    private void loadVideos() {
        videos.clear();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME, MediaStore.Video.Media.DURATION};
        String order = MediaStore.Video.Media.DISPLAY_NAME + " COLLATE NOCASE ASC";
        try (Cursor c = getContentResolver().query(collection, projection, null, null, order)) {
            if (c != null) {
                int idCol=c.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
                int nameCol=c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME);
                int folderCol=c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME);
                int durationCol=c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
                while(c.moveToNext()) {
                    long id=c.getLong(idCol);
                    String name=c.getString(nameCol);
                    String folder=c.getString(folderCol);
                    long duration=c.getLong(durationCol);
                    Uri uri=ContentUris.withAppendedId(collection,id);
                    videos.add(new Video(id,name,folder == null ? "Videos" : folder,duration,uri));
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Couldn't read videos: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        countView.setText(String.format(Locale.getDefault(), "%d VIDEOS", videos.size()));
        adapter.notifyDataSetChanged();
        if (videos.isEmpty()) Toast.makeText(this, "No local videos found on this device.", Toast.LENGTH_LONG).show();
    }

    private void playFrom(int position) {
        if (position < 0 || position >= videos.size()) return;
        if (player == null) {
            player = new ExoPlayer.Builder(this).build();
            playerView.setPlayer(player);
            player.addListener(new Player.Listener() {
                @Override public void onMediaItemTransition(MediaItem item, int reason) {
                    int index=player.getCurrentMediaItemIndex();
                    if(index >= 0 && index < videos.size()) nowPlaying.setText(videos.get(index).title);
                }
            });
        }
        ArrayList<MediaItem> queue = new ArrayList<>();
        for (Video v : videos) queue.add(MediaItem.fromUri(v.uri));
        player.setMediaItems(queue, position, 0);
        player.prepare();
        player.play();
        nowPlaying.setText(videos.get(position).title);
    }

    private static String time(long ms) {
        long sec=Math.max(0,ms/1000), h=sec/3600, m=(sec%3600)/60, s=sec%60;
        return h>0 ? String.format(Locale.getDefault(), "%d:%02d:%02d",h,m,s)
                : String.format(Locale.getDefault(), "%d:%02d",m,s);
    }

    private class VideoAdapter extends BaseAdapter {
        @Override public int getCount() { return videos.size(); }
        @Override public Object getItem(int p) { return videos.get(p); }
        @Override public long getItemId(int p) { return videos.get(p).id; }
        @Override public View getView(int p, View convert, ViewGroup parent) {
            LinearLayout row = new LinearLayout(MainActivity.this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(4), dp(10), dp(4), dp(10));
            TextView play = label("▶", 18, Color.rgb(174,158,232));
            play.setGravity(Gravity.CENTER);
            row.addView(play, new LinearLayout.LayoutParams(dp(38), dp(44)));
            LinearLayout details = new LinearLayout(MainActivity.this);
            details.setOrientation(LinearLayout.VERTICAL);
            TextView title = label(videos.get(p).title, 14, Color.WHITE);
            title.setSingleLine(true);
            TextView meta = label(videos.get(p).folder + "  ·  " + time(videos.get(p).duration), 11, Color.rgb(150,150,166));
            details.addView(title);
            details.addView(meta);
            row.addView(details, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.setOnClickListener(v -> playFrom(p));
            return row;
        }
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == REQUEST_STORAGE && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) loadVideos();
        else Toast.makeText(this, "Storage permission is needed to show your local videos.", Toast.LENGTH_LONG).show();
    }

    @Override protected void onStop() {
        super.onStop();
        if (player != null) player.pause();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (player != null) { player.release(); player=null; }
    }
}
