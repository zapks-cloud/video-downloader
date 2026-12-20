package com.zaid.vdl;

import android.view.LayoutInflater;
import android.view.View;

public abstract class BaseTab {
    protected MainActivity act;
    protected LayoutInflater inf;
    protected View root;

    public BaseTab(MainActivity a) {
        act = a;
        inf = LayoutInflater.from(a);
        root = inf.inflate(layout(), null);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        bind(root);
    }

    protected abstract int layout();
    protected abstract void bind(View v);
    public View getView() { return root; }
    public void refresh() { }
    public void onResume() { }
}
