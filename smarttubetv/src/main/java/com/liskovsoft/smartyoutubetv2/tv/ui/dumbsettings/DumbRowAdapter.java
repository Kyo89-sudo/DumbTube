package com.liskovsoft.smartyoutubetv2.tv.ui.dumbsettings;

import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.liskovsoft.smartyoutubetv2.tv.R;

import java.util.ArrayList;
import java.util.List;

/**
 * DumbTube: rows of the two-pane settings screen (headers and focusable rows)
 */
public class DumbRowAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ROW = 1;

    public static class Row {
        final boolean isHeader;
        final CharSequence title;
        final CharSequence description;
        final CharSequence value;
        final int iconResId;
        final Runnable onClick;
        final Runnable onFocus;

        private Row(boolean isHeader, CharSequence title, CharSequence description, CharSequence value,
                    int iconResId, Runnable onClick, Runnable onFocus) {
            this.isHeader = isHeader;
            this.title = title;
            this.description = description;
            this.value = value;
            this.iconResId = iconResId;
            this.onClick = onClick;
            this.onFocus = onFocus;
        }

        public static Row header(CharSequence title) {
            return new Row(true, title, null, null, 0, null, null);
        }

        public static Row item(CharSequence title, CharSequence description, CharSequence value, Runnable onClick) {
            return new Row(false, title, description, value, 0, onClick, null);
        }

        public static Row section(CharSequence title, int iconResId, Runnable onClick, Runnable onFocus) {
            return new Row(false, title, null, null, iconResId, onClick, onFocus);
        }
    }

    private List<Row> mRows = new ArrayList<>();
    private int mActivatedPosition = -1;

    public DumbRowAdapter() {
        // Same position = same item: the focused row survives a rebuild
        setHasStableIds(true);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    public void setRows(List<Row> rows) {
        mRows = rows;
        notifyDataSetChanged();
    }

    public void setActivated(int position) {
        int old = mActivatedPosition;
        mActivatedPosition = position;
        if (old >= 0) notifyItemChanged(old);
        if (position >= 0) notifyItemChanged(position);
    }

    /**
     * First focusable row at or after the given position
     */
    public int findFocusable(int position) {
        for (int i = Math.max(0, position); i < mRows.size(); i++) {
            if (!mRows.get(i).isHeader) {
                return i;
            }
        }

        for (int i = Math.min(position, mRows.size() - 1); i >= 0; i--) {
            if (!mRows.get(i).isHeader) {
                return i;
            }
        }

        return -1;
    }

    @Override
    public int getItemViewType(int position) {
        return mRows.get(position).isHeader ? TYPE_HEADER : TYPE_ROW;
    }

    @Override
    public int getItemCount() {
        return mRows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        View view = inflater.inflate(viewType == TYPE_HEADER ? R.layout.item_dumb_header : R.layout.item_dumb_row, parent, false);
        return new RecyclerView.ViewHolder(view) {};
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = mRows.get(position);
        View view = holder.itemView;

        if (row.isHeader) {
            ((TextView) view).setText(row.title);
            return;
        }

        TextView title = view.findViewById(R.id.dumb_row_title);
        TextView description = view.findViewById(R.id.dumb_row_description);
        TextView value = view.findViewById(R.id.dumb_row_value);
        ImageView icon = view.findViewById(R.id.dumb_row_icon);

        title.setText(row.title);

        description.setVisibility(TextUtils.isEmpty(row.description) ? View.GONE : View.VISIBLE);
        description.setText(row.description);

        value.setVisibility(TextUtils.isEmpty(row.value) ? View.GONE : View.VISIBLE);
        value.setText(row.value);

        if (row.iconResId != 0) {
            icon.setVisibility(View.VISIBLE);
            icon.setImageResource(row.iconResId);
        } else {
            icon.setVisibility(View.GONE);
        }

        view.setActivated(position == mActivatedPosition);

        view.setOnClickListener(v -> {
            if (row.onClick != null) {
                row.onClick.run();
            }
        });

        view.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus && row.onFocus != null) {
                row.onFocus.run();
            }
        });
    }
}
