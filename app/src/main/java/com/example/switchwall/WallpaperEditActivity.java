package com.example.switchwall;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;

public class WallpaperEditActivity extends AppCompatActivity
        implements ThumbnailAdapter.OnThumbClickListener,
        ThumbnailAdapter.OnThumbDeleteListener {

    public static final int MAX_IMAGES = 30;

    private TextView tvTitle;
    private TextView tvCount;
    private Button btnAddImages;
    private Button btnApply;
    private RecyclerView rvThumbnails;

    private ThumbnailAdapter thumbnailAdapter;
    private final ArrayList<Uri> imageUris = new ArrayList<>();

    private String profileKey = "default_profile";

    private final ActivityResultLauncher<Intent> pickImagesLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != Activity.RESULT_OK) return;

                        Intent data = result.getData();
                        if (data == null) return;

                        boolean added = false;

                        Set<String> existing = new LinkedHashSet<>();
                        for (Uri uri : imageUris) {
                            existing.add(uri.toString());
                        }

                        if (data.getClipData() != null) {
                            int count = data.getClipData().getItemCount();

                            for (int i = 0; i < count; i++) {
                                if (imageUris.size() >= MAX_IMAGES) break;

                                Uri uri = data.getClipData().getItemAt(i).getUri();
                                if (uri == null) continue;

                                takePersistablePermissionSafely(data, uri);

                                String key = uri.toString();
                                if (existing.contains(key)) continue;

                                imageUris.add(uri);
                                existing.add(key);
                                added = true;
                            }
                        } else if (data.getData() != null) {
                            if (imageUris.size() < MAX_IMAGES) {
                                Uri uri = data.getData();
                                takePersistablePermissionSafely(data, uri);

                                String key = uri.toString();
                                if (!existing.contains(key)) {
                                    imageUris.add(uri);
                                    existing.add(key);
                                    added = true;
                                }
                            }
                        }

                        if (added) {
                            thumbnailAdapter.notifyDataSetChanged();
                            updateCountText();
                        } else {
                            Toast.makeText(
                                    this,
                                    "최대 " + MAX_IMAGES + "장까지 선택할 수 있어요.",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }
                    });

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_wallpaper_edit);

        String keyFromIntent = getIntent().getStringExtra("profile_key");
        if (keyFromIntent != null && !keyFromIntent.isEmpty()) {
            profileKey = keyFromIntent;
        }

        tvTitle = findViewById(R.id.tvTitle);
        tvCount = findViewById(R.id.tvCount);
        btnAddImages = findViewById(R.id.btnAddImages);
        btnApply = findViewById(R.id.btnApply);
        rvThumbnails = findViewById(R.id.rvThumbnails);

        tvTitle.setText(getTitleTextFromKey(profileKey));

        thumbnailAdapter = new ThumbnailAdapter(imageUris, this, this);
        rvThumbnails.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        );
        rvThumbnails.setAdapter(thumbnailAdapter);

        loadImagesFromPrefs();
        updateCountText();

        btnAddImages.setOnClickListener(v -> openSystemDocumentPicker());

        btnApply.setOnClickListener(v -> {
            saveImagesToPrefs();
            Toast.makeText(this, "저장 완료!", Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    private void openSystemDocumentPicker() {
        if (imageUris.size() >= MAX_IMAGES) {
            Toast.makeText(
                    this,
                    "최대 " + MAX_IMAGES + "장까지 선택할 수 있어요.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        pickImagesLauncher.launch(intent);
    }

    private void takePersistablePermissionSafely(Intent data, Uri uri) {
        try {
            int takeFlags = data.getFlags() & (
                    Intent.FLAG_GRANT_READ_URI_PERMISSION |
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            );

            getContentResolver().takePersistableUriPermission(uri, takeFlags);
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onThumbClick(int position) {
        if (position < 0 || position >= imageUris.size()) return;

        Uri uri = imageUris.get(position);
        boolean isLock = profileKey.endsWith("_lock");

        Intent intent = new Intent(this, PreviewActivity.class);
        intent.putExtra("image_uri", uri.toString());
        intent.putExtra("is_lock", isLock);
        startActivity(intent);
    }

    @Override
    public void onThumbDelete(int position) {
        if (position < 0 || position >= imageUris.size()) return;

        imageUris.remove(position);
        thumbnailAdapter.notifyItemRemoved(position);
        updateCountText();
    }

    private void saveImagesToPrefs() {
        SharedPreferences prefs = getSharedPreferences("wallpapers", MODE_PRIVATE);
        SharedPreferences.Editor editor = prefs.edit();

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < imageUris.size(); i++) {
            sb.append(imageUris.get(i));
            if (i < imageUris.size() - 1) sb.append("|");
        }

        editor.putString(profileKey, sb.toString());
        editor.apply();
    }

    private void loadImagesFromPrefs() {
        SharedPreferences prefs = getSharedPreferences("wallpapers", MODE_PRIVATE);
        String saved = prefs.getString(profileKey, "");
        if (saved == null || saved.isEmpty()) return;

        String[] arr = saved.split("\\|");
        for (String s : arr) {
            if (!s.isEmpty()) {
                imageUris.add(Uri.parse(s));
            }
        }
        thumbnailAdapter.notifyDataSetChanged();
    }

    private void updateCountText() {
        tvCount.setText(imageUris.size() + " / " + MAX_IMAGES + "장");
    }

    private String getTitleTextFromKey(String key) {
        switch (key) {
            case "personal_home":
                return "개인 모드 · 홈 화면";
            case "personal_lock":
                return "개인 모드 · 잠금화면";
            case "work_home":
                return "업무 모드 · 홈 화면";
            case "work_lock":
                return "업무 모드 · 잠금화면";
        }
        return "배경 사진 편집";
    }
}