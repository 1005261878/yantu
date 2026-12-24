package cn.suishou.list;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

abstract class Ui extends Activity {
    static final int INK=0xff19372f, GREEN=0xff126b57, SOFT=0xffddf2e9, MUTED=0xff536c63,
        BROWN=0xff91431c, PEACH=0xffffedda, PAPER=0xfffffefa, RED=0xffa72c2c;
    int dp(int n) { return Math.round(getResources().getDisplayMetrics().density*n); }
    LinearLayout box(boolean row) {
        LinearLayout v=new LinearLayout(this);
        v.setOrientation(row?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        v.setGravity(row?Gravity.CENTER_VERTICAL:Gravity.START);
        return v;
    }
    TextView text(String s, int size, int color, boolean bold) {
        TextView v=new TextView(this);
        v.setText(s);
        v.setTextSize(size);
        v.setTextColor(color);
        v.setGravity(Gravity.CENTER_VERTICAL);
        if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
        return v;
    }
    void round(View v,int color,int radius) {
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        v.setBackground(shape);
    }
    TextView action(String s,int fg,int bg,View.OnClickListener click) {
        TextView v=text(s,15,fg,true);
        v.setGravity(Gravity.CENTER);
        v.setMinHeight(dp(46));
        v.setPadding(dp(12),dp(6),dp(12),dp(6));
        v.setFocusable(true);
        round(v,bg,18);
        v.setOnClickListener(click);
        return v;
    }
    void flex(LinearLayout parent,View child) {
        parent.addView(child,new LinearLayout.LayoutParams(0,-2,1));
    }
    void gap(LinearLayout parent,int size) {
        parent.addView(new View(this),dp(size),dp(size));
    }
}
