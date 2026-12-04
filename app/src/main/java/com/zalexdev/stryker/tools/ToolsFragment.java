package com.zalexdev.stryker.tools;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.zalexdev.stryker.R;
import com.zalexdev.stryker.utils.HudGridDrawable;

/**
 * Bottom-nav "Tools": a categorized grid of every tool in the registry, reusing the
 * existing gating via {@link com.zalexdev.stryker.MainActivity#openTool(int)}.
 */
public class ToolsFragment extends Fragment {

    private static final int SPAN = 3;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_tools, container, false);
        HudGridDrawable.apply(root);
        RecyclerView rv = (RecyclerView) root;
        ToolsAdapter adapter = new ToolsAdapter();
        GridLayoutManager lm = new GridLayoutManager(requireContext(), SPAN);
        lm.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return adapter.spanSizeFor(position, SPAN);
            }
        });
        rv.setLayoutManager(lm);
        rv.setAdapter(adapter);
        return root;
    }
}
