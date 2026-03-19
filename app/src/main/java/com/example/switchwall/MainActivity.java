package com.example.switchwall;

import android.app.AppOpsManager;
import android.app.WallpaperManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private static final String TAG = "SwitchWallMain";

    private TextView tvModeStatus;
    private Button btnPersonalMode, btnWorkMode;

    private static final String PREFS_NAME = "switchwall_prefs";

    private static final String KEY_CURRENT_MODE = "current_mode";
    private static final String KEY_OVERLAY_REQUESTED_ONCE = "overlay_requested_once";
    private static final String KEY_USAGE_ACCESS_REQUESTED_ONCE = "usage_access_requested_once";

    private static final String KEY_PERSONAL_HOME_URIS = "personal_home_uris";
    private static final String KEY_PERSONAL_LOCK_URIS = "personal_lock_uris";
    private static final String KEY_WORK_HOME_URIS   = "work_home_uris";
    private static final String KEY_WORK_LOCK_URIS   = "work_lock_uris";

    private static final String KEY_PERSONAL_HOME_INDEX = "personal_home_index";
    private static final String KEY_PERSONAL_LOCK_INDEX = "personal_lock_index";
    private static final String KEY_WORK_HOME_INDEX     = "work_home_index";
    private static final String KEY_WORK_LOCK_INDEX     = "work_lock_index";

    private static final String KEY_ALBUM_REGISTRY = "album_registry_v1";

    private boolean waitingOverlayPermissionResult = false;
    private boolean waitingUsageAccessResult = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvModeStatus = findViewById(R.id.tvModeStatus);
        btnPersonalMode = findViewById(R.id.btnPersonalMode);
        btnWorkMode = findViewById(R.id.btnWorkMode);

        tvModeStatus.setText("SwitchWall - 모드를 선택하세요");

        ensureRequiredPermissionsAndStart();
        //syncAllConfiguredWallpapersToAlbum(this);

        btnPersonalMode.setOnClickListener(v -> {
            saveCurrentMode(ModeActivity.MODE_PERSONAL);
            startOverlayServiceWithMode(ModeActivity.MODE_PERSONAL);

            Intent intent = new Intent(this, ModeActivity.class);
            intent.putExtra("mode", ModeActivity.MODE_PERSONAL);
            startActivity(intent);
        });

        btnWorkMode.setOnClickListener(v -> {
            saveCurrentMode(ModeActivity.MODE_WORK);
            startOverlayServiceWithMode(ModeActivity.MODE_WORK);

            Intent intent = new Intent(this, ModeActivity.class);
            intent.putExtra("mode", ModeActivity.MODE_WORK);
            startActivity(intent);
        });
    }

    //@Override
//    protected void onResume() {
//        super.onResume();
//
//        if (waitingOverlayPermissionResult) {
//            waitingOverlayPermissionResult = false;
//
//            if (!hasOverlayPermission()) {
//                Toast.makeText(
//                        this,
//                        "상단 탭 기능을 사용하려면 오버레이 권한을 허용해주세요.",
//                        Toast.LENGTH_SHORT
//                ).show();
//            }
//        }
//
//        if (waitingUsageAccessResult) {
//            waitingUsageAccessResult = false;
//
//            if (!hasUsageStatsPermission()) {
//                Toast.makeText(
//                        this,
//                        "홈 화면 감지를 위해 사용기록 접근 권한을 허용해주세요.",
//                        Toast.LENGTH_SHORT
//                ).show();
//            }
//        }
//
//        if (hasOverlayPermission() && hasUsageStatsPermission()) {
//            int savedMode = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
//                    .getInt(KEY_CURRENT_MODE, ModeActivity.MODE_PERSONAL);
//            startOverlayServiceWithMode(savedMode);
//        }
//
//        syncAllConfiguredWallpapersToAlbum(this);
//    }

    private void saveCurrentMode(int mode) {
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .edit()
                .putInt(KEY_CURRENT_MODE, mode)
                .commit();
    }

    private void ensureRequiredPermissionsAndStart() {
        if (!hasOverlayPermission()) {
            requestOverlayPermissionIfNeeded();
            return;
        }

        if (!hasUsageStatsPermission()) {
            requestUsageAccessIfNeeded();
            return;
        }

        int savedMode = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getInt(KEY_CURRENT_MODE, ModeActivity.MODE_PERSONAL);
        startOverlayServiceWithMode(savedMode);
    }

    private boolean hasOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    private boolean hasUsageStatsPermission() {
        try {
            AppOpsManager appOps = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            if (appOps == null) return false;

            int mode;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                mode = appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        getPackageName()
                );
            } else {
                mode = appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        android.os.Process.myUid(),
                        getPackageName()
                );
            }

            return mode == AppOpsManager.MODE_ALLOWED;

        } catch (Exception e) {
            Log.e(TAG, "hasUsageStatsPermission failed", e);
            return false;
        }
    }

    private void requestOverlayPermissionIfNeeded() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean alreadyRequested = prefs.getBoolean(KEY_OVERLAY_REQUESTED_ONCE, false);

        if (!alreadyRequested) {
            prefs.edit().putBoolean(KEY_OVERLAY_REQUESTED_ONCE, true).apply();
        }

        waitingOverlayPermissionResult = true;

        try {
            Intent intent = new Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())
            );
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "requestOverlayPermissionIfNeeded failed", e);
            Toast.makeText(this, "오버레이 권한 설정 화면을 열 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void requestUsageAccessIfNeeded() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        boolean alreadyRequested = prefs.getBoolean(KEY_USAGE_ACCESS_REQUESTED_ONCE, false);

        if (!alreadyRequested) {
            prefs.edit().putBoolean(KEY_USAGE_ACCESS_REQUESTED_ONCE, true).apply();
        }

        waitingUsageAccessResult = true;

        try {
            Intent intent = new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS);
            startActivity(intent);
        } catch (Exception e) {
            Log.e(TAG, "requestUsageAccessIfNeeded failed", e);
            Toast.makeText(this, "사용기록 접근 설정 화면을 열 수 없습니다.", Toast.LENGTH_SHORT).show();
        }
    }

    private void startOverlayService() {
        if (!hasOverlayPermission() || !hasUsageStatsPermission()) {
            Log.d(TAG, "startOverlayService skipped: permission missing");
            return;
        }

        Intent intent = new Intent(this, OverlayControlService.class);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception e) {
            Log.e(TAG, "startOverlayService failed", e);
        }
    }

    private void startOverlayServiceWithMode(int mode) {
        if (!hasOverlayPermission() || !hasUsageStatsPermission()) {
            Log.d(TAG, "startOverlayServiceWithMode skipped: permission missing");
            return;
        }

        Intent intent = new Intent(this, OverlayControlService.class);
        intent.putExtra(OverlayControlService.EXTRA_MODE, mode);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception e) {
            Log.e(TAG, "startOverlayServiceWithMode failed", e);
        }
    }

    public static void applyModeStatic(Context ctx, boolean isPersonal) {
        applyModeStatic(ctx, isPersonal, 1);
    }

    public static void applyModeStatic(Context ctx, boolean isPersonal, int direction) {
        String homeKey      = isPersonal ? KEY_PERSONAL_HOME_URIS  : KEY_WORK_HOME_URIS;
        String lockKey      = isPersonal ? KEY_PERSONAL_LOCK_URIS  : KEY_WORK_LOCK_URIS;
        String homeIndexKey = isPersonal ? KEY_PERSONAL_HOME_INDEX : KEY_WORK_HOME_INDEX;
        String lockIndexKey = isPersonal ? KEY_PERSONAL_LOCK_INDEX : KEY_WORK_LOCK_INDEX;

        SharedPreferences prefs =
                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        ArrayList<Uri> homeList = loadList(prefs.getString(homeKey, ""));
        ArrayList<Uri> lockList = loadList(prefs.getString(lockKey, ""));

        int currentHomeIndex = prefs.getInt(homeIndexKey, -1);
        int currentLockIndex = prefs.getInt(lockIndexKey, -1);

        StepResult homeResult = stepUri(homeList, currentHomeIndex, direction);
        StepResult lockResult = stepUri(lockList, currentLockIndex, direction);

        prefs.edit()
                .putInt(homeIndexKey, homeResult.index)
                .putInt(lockIndexKey, lockResult.index)
                .apply();

        Log.d(TAG, "applyModeStatic START"
                + " isPersonal=" + isPersonal
                + " direction=" + direction
                + " homeIndex=" + homeResult.index
                + " lockIndex=" + lockResult.index);

        applyWallpaper(ctx, homeResult.uri, lockResult.uri);

        Log.d(TAG, "applyModeStatic END");
    }

    private static ArrayList<Uri> loadList(String saved) {
        ArrayList<Uri> list = new ArrayList<>();
        if (saved == null || saved.isEmpty()) return list;

        String[] parts = saved.split("\\|");
        for (String s : parts) {
            if (!s.isEmpty()) {
                list.add(Uri.parse(s));
            }
        }
        return list;
    }

    private static class StepResult {
        final Uri uri;
        final int index;

        StepResult(Uri uri, int index) {
            this.uri = uri;
            this.index = index;
        }
    }

    private static StepResult stepUri(ArrayList<Uri> list, int currentIndex, int direction) {
        if (list.isEmpty()) {
            return new StepResult(null, -1);
        }

        int size = list.size();
        int nextIndex;

        if (currentIndex < 0 || currentIndex >= size) {
            nextIndex = 0;
        } else {
            nextIndex = (currentIndex + direction) % size;
            if (nextIndex < 0) nextIndex += size;
        }

        return new StepResult(list.get(nextIndex), nextIndex);
    }

    private static void applyWallpaper(Context ctx, Uri home, Uri lock) {
        try {
            WallpaperManager wm = WallpaperManager.getInstance(ctx);
            ContentResolver resolver = ctx.getContentResolver();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                if (home != null) {
                    int[] size = getImageSize(ctx, home);
                    Log.d(TAG, "home image size = "
                            + (size != null ? size[0] + "x" + size[1] : "unknown"));

                    try (InputStream is = resolver.openInputStream(home)) {
                        if (is != null) {
                            Bitmap bmp = BitmapFactory.decodeStream(is);
                            if (bmp != null) {
                                wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_SYSTEM);
                                bmp.recycle();
                            }
                        }
                    }
                }

                if (lock != null) {
                    int[] size = getImageSize(ctx, lock);
                    Log.d(TAG, "lock image size = "
                            + (size != null ? size[0] + "x" + size[1] : "unknown"));

                    try (InputStream is = resolver.openInputStream(lock)) {
                        if (is != null) {
                            Bitmap bmp = BitmapFactory.decodeStream(is);
                            if (bmp != null) {
                                wm.setBitmap(bmp, null, true, WallpaperManager.FLAG_LOCK);
                                bmp.recycle();
                            }
                        }
                    }
                }

            } else {
                if (home != null) {
                    int[] size = getImageSize(ctx, home);
                    Log.d(TAG, "legacy home image size = "
                            + (size != null ? size[0] + "x" + size[1] : "unknown"));

                    try (InputStream is = resolver.openInputStream(home)) {
                        if (is != null) {
                            Bitmap bmp = BitmapFactory.decodeStream(is);
                            if (bmp != null) {
                                wm.setBitmap(bmp);
                                bmp.recycle();
                            }
                        }
                    }
                }
            }

        } catch (Exception e) {
            Log.e(TAG, "applyWallpaper failed", e);
        }
    }

    private static int[] getImageSize(Context ctx, Uri uri) {
        try (InputStream is = ctx.getContentResolver().openInputStream(uri)) {
            if (is == null) return null;

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(is, null, options);

            if (options.outWidth > 0 && options.outHeight > 0) {
                return new int[]{options.outWidth, options.outHeight};
            }
        } catch (Exception e) {
            Log.e(TAG, "getImageSize failed: " + uri, e);
        }
        return null;
    }

//    public static void syncAllConfiguredWallpapersToAlbum(Context ctx) {
//        try {
//            SharedPreferences prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
//
//            Set<String> desiredSources = new HashSet<>();
//
//            addAllUrisFromPref(prefs, KEY_PERSONAL_HOME_URIS, desiredSources);
//            addAllUrisFromPref(prefs, KEY_PERSONAL_LOCK_URIS, desiredSources);
//            addAllUrisFromPref(prefs, KEY_WORK_HOME_URIS, desiredSources);
//            addAllUrisFromPref(prefs, KEY_WORK_LOCK_URIS, desiredSources);
//
//            Map<String, String> registry = loadAlbumRegistry(prefs);
//            ContentResolver resolver = ctx.getContentResolver();
//
//            Set<String> existingSources = new HashSet<>(registry.keySet());
//            for (String source : existingSources) {
//                if (!desiredSources.contains(source)) {
//                    String albumUriString = registry.get(source);
//                    if (albumUriString != null) {
//                        try {
//                            resolver.delete(Uri.parse(albumUriString), null, null);
//                        } catch (Exception e) {
//                            Log.e(TAG, "delete old album image failed: " + albumUriString, e);
//                        }
//                    }
//                    registry.remove(source);
//                }
//            }
//
//            for (String source : desiredSources) {
//                if (!registry.containsKey(source)) {
//                    Uri saved = saveToSwitchWallAlbum(ctx, Uri.parse(source));
//                    if (saved != null) {
//                        registry.put(source, saved.toString());
//                    }
//                }
//            }
//
//            saveAlbumRegistry(prefs, registry);
//
//        } catch (Exception e) {
//            Log.e(TAG, "syncAllConfiguredWallpapersToAlbum failed", e);
//        }
//    }

    private static void addAllUrisFromPref(SharedPreferences prefs, String key, Set<String> outSet) {
        String joined = prefs.getString(key, "");
        if (joined == null || joined.isEmpty()) return;

        String[] parts = joined.split("\\|");
        for (String s : parts) {
            if (s != null && !s.trim().isEmpty()) {
                outSet.add(s.trim());
            }
        }
    }

    private static Map<String, String> loadAlbumRegistry(SharedPreferences prefs) {
        Map<String, String> map = new HashMap<>();
        String raw = prefs.getString(KEY_ALBUM_REGISTRY, "");
        if (raw == null || raw.isEmpty()) return map;

        String[] lines = raw.split("\n");
        for (String line : lines) {
            if (line == null || line.isEmpty()) continue;

            int sep = line.indexOf('\t');
            if (sep <= 0 || sep >= line.length() - 1) continue;

            String source = line.substring(0, sep);
            String album = line.substring(sep + 1);

            if (!source.isEmpty() && !album.isEmpty()) {
                map.put(source, album);
            }
        }
        return map;
    }

    private static void saveAlbumRegistry(SharedPreferences prefs, Map<String, String> map) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : map.entrySet()) {
            sb.append(entry.getKey())
                    .append('\t')
                    .append(entry.getValue())
                    .append('\n');
        }
        prefs.edit().putString(KEY_ALBUM_REGISTRY, sb.toString()).apply();
    }

    private static Uri saveToSwitchWallAlbum(Context ctx, Uri srcUri) {
        ContentResolver resolver = ctx.getContentResolver();
        Uri destUri = null;

        try {
            if (srcUri == null) return null;

            String fileName = "SW_" + System.currentTimeMillis() + ".jpg";

            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/SwitchWall");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }

            destUri = resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
            );

            if (destUri == null) return null;

            try (InputStream in = resolver.openInputStream(srcUri);
                 OutputStream out = resolver.openOutputStream(destUri)) {

                if (in == null || out == null) {
                    resolver.delete(destUri, null, null);
                    return null;
                }

                byte[] buffer = new byte[8192];
                int len;
                while ((len = in.read(buffer)) > 0) {
                    out.write(buffer, 0, len);
                }
                out.flush();
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentValues done = new ContentValues();
                done.put(MediaStore.Images.Media.IS_PENDING, 0);
                resolver.update(destUri, done, null, null);
            }

            return destUri;

        } catch (Exception e) {
            Log.e(TAG, "saveToSwitchWallAlbum failed", e);

            if (destUri != null) {
                try {
                    resolver.delete(destUri, null, null);
                } catch (Exception ignored) {
                }
            }

            return null;
        }
    }
}