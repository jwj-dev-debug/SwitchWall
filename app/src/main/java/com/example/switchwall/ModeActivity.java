package com.example.switchwall;

import android.Manifest;
import android.app.WallpaperManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class ModeActivity extends AppCompatActivity {

    public static final int MODE_PERSONAL = 0;
    public static final int MODE_WORK = 1;

    private static final int REQ_PICK_HOME = 2001;
    private static final int REQ_PICK_LOCK = 2002;
    private static final int PERM_REQ_IMAGES = 5000;

    private static final String PREFS_NAME = "switchwall_prefs";

    private static final String KEY_PERSONAL_HOME_URIS = "personal_home_uris";
    private static final String KEY_PERSONAL_LOCK_URIS = "personal_lock_uris";
    private static final String KEY_WORK_HOME_URIS = "work_home_uris";
    private static final String KEY_WORK_LOCK_URIS = "work_lock_uris";

    private static final String KEY_PERSONAL_HOME_INDEX = "personal_home_index";
    private static final String KEY_PERSONAL_LOCK_INDEX = "personal_lock_index";
    private static final String KEY_WORK_HOME_INDEX = "work_home_index";
    private static final String KEY_WORK_LOCK_INDEX = "work_lock_index";

    private static final String KEY_CURRENT_MODE = "current_mode";

    private int mode = MODE_PERSONAL;
    private SharedPreferences prefs;

    private TextView tvModeTitle, tvModeInfo;
    private Button btnApplyNext, btnSetHome, btnSetLock;
    private ImageView ivHomePreview, ivLockPreview;

    private int pendingPickRequestCode = -1;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mode);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        mode = getIntent().getIntExtra("mode", MODE_PERSONAL);

        saveCurrentMode();
        pushModeToOverlayService();

        tvModeTitle = findViewById(R.id.tvModeTitle);
        tvModeInfo = findViewById(R.id.tvModeInfo);
        btnApplyNext = findViewById(R.id.btnApplyNext);
        btnSetHome = findViewById(R.id.btnSetHome);
        btnSetLock = findViewById(R.id.btnSetLock);
        ivHomePreview = findViewById(R.id.ivHomePreview);
        ivLockPreview = findViewById(R.id.ivLockPreview);

        if (mode == MODE_PERSONAL) {
            tvModeTitle.setText("개인 모드 설정");
        } else {
            tvModeTitle.setText("업무 모드 설정");
        }

        updateInfoAndPreviews();

        btnApplyNext.setOnClickListener(v -> applyNextImages());
        btnSetHome.setOnClickListener(v -> startPickWithPermission(REQ_PICK_HOME));
        btnSetLock.setOnClickListener(v -> startPickWithPermission(REQ_PICK_LOCK));

        ivHomePreview.setOnClickListener(v -> {
            List<Uri> homeList = loadUriList(getHomeUrisKey());
            if (homeList.isEmpty()) {
                Toast.makeText(this, "홈 사진이 없습니다.", Toast.LENGTH_SHORT).show();
                return;
            }

            int idx = getIndex(getHomeIndexKey());
            if (idx < 0 || idx >= homeList.size()) idx = 0;
            openPreview("home", homeList.get(idx));
        });

        ivLockPreview.setOnClickListener(v -> {
            List<Uri> lockList = loadUriList(getLockUrisKey());
            if (lockList.isEmpty()) {
                Toast.makeText(this, "잠금 사진이 없습니다.", Toast.LENGTH_SHORT).show();
                return;
            }

            int idx = getIndex(getLockIndexKey());
            if (idx < 0 || idx >= lockList.size()) idx = 0;
            openPreview("lock", lockList.get(idx));
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        saveCurrentMode();
        pushModeToOverlayService();
        updateInfoAndPreviews();
    }

    private void saveCurrentMode() {
        prefs.edit().putInt(KEY_CURRENT_MODE, mode).commit();
    }
    private void updateInfoAndPreviews() {
        List<Uri> homeList = loadUriList(getHomeUrisKey());
        List<Uri> lockList = loadUriList(getLockUrisKey());

        tvModeInfo.setText(
                "홈 사진: " + homeList.size() + "장 / " +
                        "잠금 사진: " + lockList.size() + "장"
        );

        if (!homeList.isEmpty()) {
            int idx = getIndex(getHomeIndexKey());
            if (idx < 0 || idx >= homeList.size()) idx = 0;
            loadThumbnailIntoView(ivHomePreview, homeList.get(idx));
        } else {
            ivHomePreview.setImageDrawable(null);
        }

        if (!lockList.isEmpty()) {
            int idx = getIndex(getLockIndexKey());
            if (idx < 0 || idx >= lockList.size()) idx = 0;
            loadThumbnailIntoView(ivLockPreview, lockList.get(idx));
        } else {
            ivLockPreview.setImageDrawable(null);
        }
    }

    private void startPickWithPermission(int requestCode) {
        pendingPickRequestCode = requestCode;

        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_MEDIA_IMAGES
            ) != PackageManager.PERMISSION_GRANTED) {

                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.READ_MEDIA_IMAGES},
                        PERM_REQ_IMAGES
                );
                return;
            }
        } else {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.READ_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED) {

                ActivityCompat.requestPermissions(
                        this,
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        PERM_REQ_IMAGES
                );
                return;
            }
        }

        openImagePicker(pendingPickRequestCode);
    }

    private void openImagePicker(int requestCode) {
        Intent intent = new Intent(
                Intent.ACTION_PICK,
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        );
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);

        startActivityForResult(
                Intent.createChooser(intent, "갤러리에서 사진 선택"),
                requestCode
        );
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == PERM_REQ_IMAGES) {
            if (grantResults.length > 0 &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED) {

                if (pendingPickRequestCode != -1) {
                    openImagePicker(pendingPickRequestCode);
                }
            } else {
                Toast.makeText(
                        this,
                        "사진 권한을 허용해야 갤러리에서 선택할 수 있어요.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (resultCode != RESULT_OK || data == null) return;

        List<Uri> selectedUris = new ArrayList<>();

        if (data.getClipData() != null) {
            int count = data.getClipData().getItemCount();
            for (int i = 0; i < count; i++) {
                Uri uri = data.getClipData().getItemAt(i).getUri();
                selectedUris.add(uri);
            }
        } else if (data.getData() != null) {
            selectedUris.add(data.getData());
        }

        for (Uri uri : selectedUris) {
            try {
                getContentResolver().takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                );
            } catch (Exception ignored) {
            }
        }

        if (selectedUris.isEmpty()) return;

        saveCurrentMode();
        pushModeToOverlayService();

        if (requestCode == REQ_PICK_HOME) {
            saveUriList(getHomeUrisKey(), selectedUris);
            resetIndex(getHomeIndexKey());
            Toast.makeText(this, "홈 사진 저장 완료", Toast.LENGTH_SHORT).show();
            openPreview("home", selectedUris.get(0));

        } else if (requestCode == REQ_PICK_LOCK) {
            saveUriList(getLockUrisKey(), selectedUris);
            resetIndex(getLockIndexKey());
            Toast.makeText(this, "잠금 사진 저장 완료", Toast.LENGTH_SHORT).show();
            openPreview("lock", selectedUris.get(0));
        }

        //MainActivity.syncAllConfiguredWallpapersToAlbum(this);
        updateInfoAndPreviews();
    }

    private void applyNextImages() {
        saveCurrentMode();
        pushModeToOverlayService();

        List<Uri> homeList = loadUriList(getHomeUrisKey());
        List<Uri> lockList = loadUriList(getLockUrisKey());

        if (homeList.isEmpty() && lockList.isEmpty()) {
            Toast.makeText(this, "먼저 사진을 설정하세요", Toast.LENGTH_SHORT).show();
            return;
        }

        Uri homeUri = null;
        Uri lockUri = null;

        int homeIdx = getIndex(getHomeIndexKey());
        int lockIdx = getIndex(getLockIndexKey());

        if (!homeList.isEmpty()) {
            if (homeIdx >= homeList.size()) homeIdx = 0;
            homeUri = homeList.get(homeIdx);
        }

        if (!lockList.isEmpty()) {
            if (lockIdx >= lockList.size()) lockIdx = 0;
            lockUri = lockList.get(lockIdx);
        }

        final int finalHomeIdx = homeIdx;
        final int finalLockIdx = lockIdx;
        final List<Uri> finalHomeList = homeList;
        final List<Uri> finalLockList = lockList;
        final Uri finalHomeUri = homeUri;
        final Uri finalLockUri = lockUri;

        new Thread(() -> {
            Bitmap homeBmp = null;
            Bitmap lockBmp = null;

            try {
                if (finalHomeUri != null) {
                    InputStream is = getContentResolver().openInputStream(finalHomeUri);
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 2;
                    homeBmp = BitmapFactory.decodeStream(is, null, opts);
                    if (is != null) is.close();
                }

                if (finalLockUri != null) {
                    InputStream is = getContentResolver().openInputStream(finalLockUri);
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 2;
                    lockBmp = BitmapFactory.decodeStream(is, null, opts);
                    if (is != null) is.close();
                }

                WallpaperManager wm = WallpaperManager.getInstance(ModeActivity.this);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    if (homeBmp != null) {
                        wm.setBitmap(homeBmp, null, true, WallpaperManager.FLAG_SYSTEM);
                    }
                    if (lockBmp != null) {
                        wm.setBitmap(lockBmp, null, true, WallpaperManager.FLAG_LOCK);
                    }
                } else {
                    if (homeBmp != null) {
                        wm.setBitmap(homeBmp);
                    }
                }

                if (!finalHomeList.isEmpty()) {
                    setIndex(getHomeIndexKey(), (finalHomeIdx + 1) % finalHomeList.size());
                }

                if (!finalLockList.isEmpty()) {
                    setIndex(getLockIndexKey(), (finalLockIdx + 1) % finalLockList.size());
                }

                //MainActivity.syncAllConfiguredWallpapersToAlbum(ModeActivity.this);

                runOnUiThread(() -> {
                    Toast.makeText(ModeActivity.this, "배경 적용 완료", Toast.LENGTH_SHORT).show();
                    updateInfoAndPreviews();
                });

            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() ->
                        Toast.makeText(ModeActivity.this, "배경 적용 중 오류 발생", Toast.LENGTH_SHORT).show()
                );
            }
        }).start();
    }

    private String getHomeUrisKey() {
        return (mode == MODE_PERSONAL) ? KEY_PERSONAL_HOME_URIS : KEY_WORK_HOME_URIS;
    }

    private String getLockUrisKey() {
        return (mode == MODE_PERSONAL) ? KEY_PERSONAL_LOCK_URIS : KEY_WORK_LOCK_URIS;
    }

    private String getHomeIndexKey() {
        return (mode == MODE_PERSONAL) ? KEY_PERSONAL_HOME_INDEX : KEY_WORK_HOME_INDEX;
    }

    private String getLockIndexKey() {
        return (mode == MODE_PERSONAL) ? KEY_PERSONAL_LOCK_INDEX : KEY_WORK_LOCK_INDEX;
    }

    private void saveUriList(String key, List<Uri> uris) {
        List<String> list = new ArrayList<>();
        for (Uri u : uris) list.add(u.toString());
        String joined = TextUtils.join("|", list);
        prefs.edit().putString(key, joined).apply();
    }

    private List<Uri> loadUriList(String key) {
        String joined = prefs.getString(key, "");
        List<Uri> res = new ArrayList<>();
        if (joined == null || joined.isEmpty()) return res;

        String[] parts = joined.split("\\|");
        for (String s : parts) {
            if (s != null && !s.isEmpty()) {
                res.add(Uri.parse(s));
            }
        }
        return res;
    }

    private int getIndex(String key) {
        return prefs.getInt(key, 0);
    }

    private void setIndex(String key, int value) {
        prefs.edit().putInt(key, value).apply();
    }

    private void resetIndex(String key) {
        setIndex(key, 0);
    }

    private void openPreview(String type, Uri uri) {
        Intent intent = new Intent(this, PreviewActivity.class);
        intent.putExtra(PreviewActivity.EXTRA_IMAGE_URI, uri.toString());
        intent.putExtra(PreviewActivity.EXTRA_IS_LOCK, "lock".equals(type));
        intent.putExtra(PreviewActivity.EXTRA_MODE, mode);
        startActivity(intent);
    }

    private void loadThumbnailIntoView(ImageView target, Uri uri) {
        try {
            InputStream is = getContentResolver().openInputStream(uri);
            if (is != null) {
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 4;
                Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
                is.close();
                target.setImageBitmap(bmp);
            } else {
                target.setImageDrawable(null);
            }
        } catch (Exception e) {
            e.printStackTrace();
            target.setImageDrawable(null);

        }
    }

    private void pushModeToOverlayService() {
        Intent intent = new Intent(this, OverlayControlService.class);
        intent.putExtra(OverlayControlService.EXTRA_MODE, mode);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}