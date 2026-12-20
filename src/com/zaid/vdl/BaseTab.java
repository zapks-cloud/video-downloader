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
    }

    /**
     * يُستدعى بعد إنشاء الكائن وانتهاء تهيئة حقوله.
     * لا نستدعي bind() من الباني لأن باني الأب يعمل قبل تهيئة حقول الابن،
     * فتصبح القوائم الفارغة null وقت setAdapter (NPE عند الإقلاع).
     */
    public void attach() { bind(root); }

    protected abstract int layout();
    protected abstract void bind(View v);
    public View getView() { return root; }
    public void refresh() { }
    public void onResume() { }
}
