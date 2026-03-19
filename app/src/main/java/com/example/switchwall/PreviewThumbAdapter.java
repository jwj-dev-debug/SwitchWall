package com.example.switchwall;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.io.InputStream;
import java.util.ArrayList;

public class PreviewThumbAdapter extends RecyclerView.Adapter<PreviewThumbAdapter.ThumbViewHolder> {

    public interface Listener {
        void onAddClick();
        void onThumbClick(int position);   // position: 실제 사진 index
        void onDeleteClick(int position);  // position: 실제 사진 index
    }

    private static final int TYPE_ADD = 0;
    private static final int TYPE_IMAGE = 1;

    private final Context context;
    private final ArrayList<Uri> images;  // 실제 사진 목록
    private final Listener listener;

    public PreviewThumbAdapter(Context context, ArrayList<Uri> images, Listener listener) {
        this.context = context;
        this.images = images;
        this.listener = listener;
    }

    @Override
    public int getItemViewType(int position) {
        // 0번 = + 타일, 나머지 = 사진
        if (position == 0) return TYPE_ADD;
        return TYPE_IMAGE;
    }

    @NonNull
    @Override
    public ThumbViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(context)
                .inflate(R.layout.item_preview_thumb, parent, false);
        return new ThumbViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ThumbViewHolder holder, int position) {
        if (getItemViewType(position) == TYPE_ADD) {
            // + 타일 모드
            holder.tvPlus.setVisibility(View.VISIBLE);
            holder.tvMinus.setVisibility(View.GONE);
            holder.ivThumb.setImageBitmap(null);

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onAddClick();
            });

        } else {
            // 사진 썸네일
            int realPos = position - 1; // 0이 +니까 실제 index는 -1
            Uri uri = images.get(realPos);

            holder.tvPlus.setVisibility(View.GONE);
            holder.tvMinus.setVisibility(View.VISIBLE);

            // 썸네일 로드
            try {
                InputStream is = context.getContentResolver().openInputStream(uri);
                if (is != null) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 4;
                    Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
                    is.close();
                    holder.ivThumb.setImageBitmap(bmp);
                } else {
                    holder.ivThumb.setImageBitmap(null);
                }
            } catch (Exception e) {
                e.printStackTrace();
                holder.ivThumb.setImageBitmap(null);
            }

            holder.itemView.setOnClickListener(v -> {
                if (listener != null) listener.onThumbClick(realPos);
            });

            holder.tvMinus.setOnClickListener(v -> {
                if (listener != null) listener.onDeleteClick(realPos);
            });
        }
    }

    @Override
    public int getItemCount() {
        // + 타일까지 포함해서 size + 1
        return images.size() + 1;
    }

    static class ThumbViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        TextView tvPlus, tvMinus;

        public ThumbViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivThumb);
            tvPlus = itemView.findViewById(R.id.tvPlus);
            tvMinus = itemView.findViewById(R.id.tvMinus);
        }
    }
}
