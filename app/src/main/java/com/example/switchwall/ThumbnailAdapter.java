package com.example.switchwall;

import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;

public class ThumbnailAdapter extends RecyclerView.Adapter<ThumbnailAdapter.ThumbViewHolder> {

    public interface OnThumbClickListener {
        void onThumbClick(int position);
    }

    public interface OnThumbDeleteListener {
        void onThumbDelete(int position);
    }

    private final ArrayList<Uri> imageUris;
    private final OnThumbClickListener clickListener;
    private final OnThumbDeleteListener deleteListener;

    public ThumbnailAdapter(ArrayList<Uri> imageUris,
                            OnThumbClickListener clickListener,
                            OnThumbDeleteListener deleteListener) {
        this.imageUris = imageUris;
        this.clickListener = clickListener;
        this.deleteListener = deleteListener;
    }

    @NonNull
    @Override
    public ThumbViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_thumbnail, parent, false);
        return new ThumbViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ThumbViewHolder holder, int position) {
        Uri uri = imageUris.get(position);
        holder.ivThumb.setImageURI(uri);

        holder.ivThumb.setOnClickListener(v -> {
            if (clickListener != null) {
                clickListener.onThumbClick(holder.getAdapterPosition());
            }
        });

        holder.btnDelete.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onThumbDelete(holder.getAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return imageUris.size();
    }

    static class ThumbViewHolder extends RecyclerView.ViewHolder {
        ImageView ivThumb;
        ImageButton btnDelete;

        ThumbViewHolder(@NonNull View itemView) {
            super(itemView);
            ivThumb = itemView.findViewById(R.id.ivThumb);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
