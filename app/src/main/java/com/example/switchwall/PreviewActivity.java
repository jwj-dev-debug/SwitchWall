package com.example.switchwall;

import android.content.ContentResolver;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.InputStream;
import java.util.ArrayList;

public class PreviewActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_URI = "image_uri";
    public static final String EXTRA_IS_LOCK = "is_lock";
    public static final String EXTRA_MODE = "mode"; // ModeActivity에서 넣어준 값 사용

    private static final int REQ_ADD_IMAGE = 3001;

    private static final String PREFS_NAME = "switchwall_prefs";
    private static final String KEY_PERSONAL_HOME_URIS = "personal_home_uris";
    private static final String KEY_PERSONAL_LOCK_URIS = "personal_lock_uris";
    private static final String KEY_WORK_HOME_URIS = "work_home_uris";
    private static final String KEY_WORK_LOCK_URIS = "work_lock_uris";

    private ImageView ivPreviewImage;
    private LinearLayout lockOverlay;
    private LinearLayout homeOverlay;
    private TextView tvPreviewTitle;
    private Button btnClosePreview;
    private RecyclerView rvThumbs;

    private int mode;         // 개인 / 업무 (int)
    private boolean isLock;   // 잠금 / 홈

    private SharedPreferences prefs;
    private ArrayList<Uri> imageList = new ArrayList<>();
    private PreviewThumbAdapter adapter;

    private int currentIndex = 0;  // 현재 크게 보여주는 사진 index (imageList 기준)

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_preview);

        ivPreviewImage = findViewById(R.id.ivPreviewImage);
        lockOverlay = findViewById(R.id.lockOverlay);
        homeOverlay = findViewById(R.id.homeOverlay);
        tvPreviewTitle = findViewById(R.id.tvPreviewTitle);
        btnClosePreview = findViewById(R.id.btnClosePreview);
        rvThumbs = findViewById(R.id.rvThumbs);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        // 인텐트에서 값 받기
        String uriString = getIntent().getStringExtra(EXTRA_IMAGE_URI);
        isLock = getIntent().getBooleanExtra(EXTRA_IS_LOCK, false);
        mode = getIntent().getIntExtra(EXTRA_MODE, ModeActivity.MODE_PERSONAL);

        // 홈 / 잠금 스타일에 따라 오버레이 토글
        if (isLock) {
            lockOverlay.setVisibility(View.VISIBLE);
            homeOverlay.setVisibility(View.GONE);
            tvPreviewTitle.setText("잠금화면 미리보기");
        } else {
            lockOverlay.setVisibility(View.GONE);
            homeOverlay.setVisibility(View.VISIBLE);
            tvPreviewTitle.setText("홈 화면 미리보기");
        }

        // 현재 리스트 로드
        loadListFromPrefs();

        // 현재 인덱스 찾기 (넘어온 uri가 리스트 중 몇 번째인지)
        if (uriString != null && !uriString.isEmpty()) {
            Uri target = Uri.parse(uriString);
            for (int i = 0; i < imageList.size(); i++) {
                if (imageList.get(i).toString().equals(target.toString())) {
                    currentIndex = i;
                    break;
                }
            }
            // 처음 큰 이미지 표시
            loadImageIntoView(imageList.get(currentIndex));
        } else if (!imageList.isEmpty()) {
            // uri가 안 넘어왔지만 리스트는 있음 → 0번 표시
            currentIndex = 0;
            loadImageIntoView(imageList.get(0));
        } else {
            Toast.makeText(this, "미리볼 이미지가 없어요.", Toast.LENGTH_SHORT).show();
        }

        // 썸네일 RecyclerView 세팅
        rvThumbs.setLayoutManager(
                new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        );
        adapter = new PreviewThumbAdapter(this, imageList, new PreviewThumbAdapter.Listener() {
            @Override
            public void onAddClick() {
                // + 눌렀을 때 → 갤러리 열어서 이미지 추가
                openImagePicker();
            }

            @Override
            public void onThumbClick(int position) {
                // 썸네일 누르면 그 사진을 크게 보여주기
                if (position >= 0 && position < imageList.size()) {
                    currentIndex = position;
                    loadImageIntoView(imageList.get(position));
                }
            }

            @Override
            public void onDeleteClick(int position) {
                // - 눌렀을 때 삭제
                if (position < 0 || position >= imageList.size()) return;

                imageList.remove(position);
                saveListToPrefs();

                if (imageList.isEmpty()) {
                    ivPreviewImage.setImageBitmap(null);
                    Toast.makeText(PreviewActivity.this, "사진이 모두 삭제되었습니다.", Toast.LENGTH_SHORT).show();
                } else {
                    if (currentIndex >= imageList.size()) currentIndex = imageList.size() - 1;
                    loadImageIntoView(imageList.get(currentIndex));
                }

                adapter.notifyDataSetChanged();
            }
        });
        rvThumbs.setAdapter(adapter);

        // 닫기 버튼
        btnClosePreview.setOnClickListener(v -> finish());
    }

    /** 큰 미리보기 이미지 로딩 */
    private void loadImageIntoView(Uri uri) {
        try {
            ContentResolver resolver = getContentResolver();
            try (InputStream is = resolver.openInputStream(uri)) {
                if (is != null) {
                    Bitmap bmp = BitmapFactory.decodeStream(is);
                    ivPreviewImage.setImageBitmap(bmp);
                } else {
                    Toast.makeText(this, "이미지를 불러올 수 없어요.", Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
            Toast.makeText(this, "미리보기 중 오류가 발생했어요.", Toast.LENGTH_SHORT).show();
        }
    }

    // 현재 모드/홈·잠금에 맞는 key 구하기
    private String getUrisKey() {
        if (mode == ModeActivity.MODE_PERSONAL) {
            return isLock ? KEY_PERSONAL_LOCK_URIS : KEY_PERSONAL_HOME_URIS;
        } else {
            return isLock ? KEY_WORK_LOCK_URIS : KEY_WORK_HOME_URIS;
        }
    }

    /** SharedPreferences 에서 리스트 로드 */
    private void loadListFromPrefs() {
        imageList.clear();
        String joined = prefs.getString(getUrisKey(), "");
        if (joined == null || joined.isEmpty()) return;

        String[] parts = joined.split("\\|");
        for (String s : parts) {
            imageList.add(Uri.parse(s));
        }
    }

    /** SharedPreferences 에 리스트 저장 */
    private void saveListToPrefs() {
        ArrayList<String> sList = new ArrayList<>();
        for (Uri u : imageList) {
            sList.add(u.toString());
        }
        String joined = TextUtils.join("|", sList);
        prefs.edit().putString(getUrisKey(), joined).apply();
    }

    /** + 타일 눌렀을 때 갤러리 열기 (한 장 또는 여러 장 추가) */
    private void openImagePicker() {
        Intent intent = new Intent(Intent.ACTION_PICK,
                android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        intent.setType("image/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startActivityForResult(
                Intent.createChooser(intent, "갤러리에서 사진 선택"),
                REQ_ADD_IMAGE
        );
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_ADD_IMAGE && resultCode == RESULT_OK && data != null) {
            ArrayList<Uri> newUris = new ArrayList<>();

            if (data.getClipData() != null) {
                int count = data.getClipData().getItemCount();
                for (int i = 0; i < count; i++) {
                    Uri uri = data.getClipData().getItemAt(i).getUri();
                    newUris.add(uri);
                }
            } else if (data.getData() != null) {
                newUris.add(data.getData());
            }

            if (newUris.isEmpty()) return;

            // 기존 리스트에 이어붙이기
            imageList.addAll(newUris);
            saveListToPrefs();
            adapter.notifyDataSetChanged();

            // 방금 추가한 것 중 첫 번째를 크게 보여주기
            currentIndex = imageList.size() - newUris.size();
            loadImageIntoView(imageList.get(currentIndex));
        }
    }
}
