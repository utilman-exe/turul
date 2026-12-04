package com.zalexdev.stryker.tools;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.zalexdev.stryker.MainActivity;
import com.zalexdev.stryker.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Categorized tool grid for the Tools screen. Builds rows from the public registry
 * accessors on {@link MainActivity}; a tile tap calls {@link MainActivity#openTool(int)}
 * so the existing rootless/VM gating is reused unchanged.
 */
public class ToolsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    static final int TYPE_SECTION = 0;
    static final int TYPE_TILE = 1;

    private static final class Row {
        final int type;
        final String section;   // for TYPE_SECTION
        final int rowId;        // for TYPE_TILE
        Row(int type, String section, int rowId) {
            this.type = type; this.section = section; this.rowId = rowId;
        }
    }

    private final List<Row> rows = new ArrayList<>();

    public ToolsAdapter() {
        int index = 1;
        for (String category : MainActivity.categoryOrder()) {
            List<Integer> ids = new ArrayList<>();
            for (int id : MainActivity.toolIdsForCategory(category)) {
                if (id == R.id.dasboard_item) continue; // Dashboard is the Home destination
                ids.add(id);
            }
            if (ids.isEmpty()) continue;
            rows.add(new Row(TYPE_SECTION, String.format("%02d / %s", index++, category), 0));
            for (int id : ids) rows.add(new Row(TYPE_TILE, null, id));
        }
    }

    /** Full-width for section headers, single cell for tiles. */
    public int spanSizeFor(int position, int spanCount) {
        return rows.get(position).type == TYPE_SECTION ? spanCount : 1;
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_SECTION) {
            return new SectionVH(inf.inflate(R.layout.item_tool_section, parent, false));
        }
        return new TileVH(inf.inflate(R.layout.item_tool_tile, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Row row = rows.get(position);
        if (holder instanceof SectionVH) {
            ((SectionVH) holder).title.setText(row.section);
            return;
        }
        TileVH vh = (TileVH) holder;
        vh.label.setText(MainActivity.toolTitle(row.rowId));
        int icon = MainActivity.toolIcon(row.rowId);
        if (icon != 0) vh.icon.setImageResource(icon);
        boolean rootOnly = MainActivity.toolRootOnly(row.rowId);
        int tint = ContextCompat.getColor(vh.itemView.getContext(),
                rootOnly ? R.color.signal_crit : R.color.hud_accent);
        vh.icon.setColorFilter(tint);
        vh.itemView.setOnClickListener(v -> {
            if (v.getContext() instanceof MainActivity) {
                ((MainActivity) v.getContext()).openTool(row.rowId);
            }
        });
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    static final class SectionVH extends RecyclerView.ViewHolder {
        final TextView title;
        SectionVH(@NonNull View v) { super(v); title = v.findViewById(R.id.section_title); }
    }

    static final class TileVH extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView label;
        TileVH(@NonNull View v) {
            super(v);
            icon = v.findViewById(R.id.tile_icon);
            label = v.findViewById(R.id.tile_label);
        }
    }
}
