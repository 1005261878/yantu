package cn.suishou.list;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.util.List;

public final class Board extends AppWidgetProvider {
    private static final String DONE = "cn.suishou.list.DONE";
    // Bound binder payload size even when the local history grows.
    static final int MAX = 40;
    static void refresh(Context c) {
        AppWidgetManager manager = AppWidgetManager.getInstance(c);
        update(c, manager, manager.getAppWidgetIds(new ComponentName(c, Board.class)));
    }
    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        update(c,manager,ids);
    }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager manager, int id, Bundle options) {
        update(c,manager,new int[]{id});
    }
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
            refresh(c);
        } else if (DONE.equals(i.getAction())) {
            long id = i.getLongExtra("id",0);
            if (id > 0) {
                Store.get(c).close(id,false,true);
                refresh(c);
            }
        } else super.onReceive(c,i);
    }
    private static void update(Context c, AppWidgetManager m, int[] ids) {
        if (ids.length == 0) return;
        RemoteViews v = new RemoteViews(c.getPackageName(),R.layout.board);
        bind(c,v,false);
        bind(c,v,true);
        m.updateAppWidget(ids,v);
        if (Build.VERSION.SDK_INT < 31) {
            m.notifyAppWidgetViewDataChanged(ids,R.id.task_list);
            m.notifyAppWidgetViewDataChanged(ids,R.id.goal_list);
        }
    }
    private static void bind(Context c, RemoteViews v, boolean goal) {
        int list = goal ? R.id.goal_list : R.id.task_list;
        int title = goal ? R.id.goal_title : R.id.task_title;
        int empty = goal ? R.id.goal_empty : R.id.task_empty;
        int add = goal ? R.id.goal_add : R.id.task_add;
        String name = goal ? "长期目标" : "近期待办";
        List<Store.Item> items = Store.get(c).list(goal,false,MAX+1);
        v.setTextViewText(title,name+"  "+(items.size()>MAX?"40+ ›":items.size()+" ›"));
        v.setContentDescription(title,"打开清单管理，查看全部"+name);
        int fixed = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        v.setOnClickPendingIntent(title, PendingIntent.getActivity(c, title,
            new Intent(c,MainActivity.class).putExtra("goal",goal)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),fixed));
        Intent quick = new Intent(c,EntryActivity.class).putExtra("goal",goal)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent insert = PendingIntent.getActivity(c,add,quick,fixed);
        v.setOnClickPendingIntent(add,insert);
        v.setOnClickPendingIntent(empty,insert);
        // Replace the initial layout's startup hint only after live actions are bound.
        v.setTextViewText(empty,goal?"写下想坚持的目标":"记下今天或本周的事");
        v.setEmptyView(list,empty);
        int fill = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) fill |= PendingIntent.FLAG_MUTABLE;
        PendingIntent tap = goal ? PendingIntent.getActivity(c,list,quick,fill)
            : PendingIntent.getBroadcast(c,list,new Intent(c,Board.class).setAction(DONE),fill);
        v.setPendingIntentTemplate(list,tap);
        if (Build.VERSION.SDK_INT >= 31) {
            Modern.header(c,v,goal,title,add,empty);
            Modern.bind(c,v,list,items);
        } else {
            Intent source = new Intent(c,Rows.class).setData(Uri.parse("suishou://list/"+list))
                .putExtra("goal",goal);
            v.setRemoteAdapter(list,source);
        }
    }
    static RemoteViews row(Context c, Store.Item item) {
        RemoteViews r = new RemoteViews(c.getPackageName(),item.goal?R.layout.goal:R.layout.task);
        r.setTextViewText(R.id.label,item.label);
        if (Build.VERSION.SDK_INT >= 31) Modern.sizeRow(c,r);
        // Only the check control carries a task ID. List taps outside it cannot finish a task.
        int hit = item.goal ? R.id.item : R.id.mark;
        r.setContentDescription(hit,(item.goal?"编辑目标，":"完成待办，")+item.label);
        r.setOnClickFillInIntent(hit,new Intent().putExtra("id",item.id));
        return r;
    }
    @android.annotation.TargetApi(31)
    private static final class Modern {
        // Some hosts inflate widget XML at a lower density than the app.
        // Resolve sizes in the provider, including the user's font scaling.
        private static final int PX=TypedValue.COMPLEX_UNIT_PX;
        static int dp(DisplayMetrics d,int value) { return Math.round(value*d.density); }
        static void font(RemoteViews views,int id,int sp,DisplayMetrics d) {
            views.setTextViewTextSize(id,PX,TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,sp,d));
        }
        static void square(RemoteViews views,int id,int size,int pad) {
            views.setViewLayoutWidth(id,size,PX);
            views.setViewLayoutHeight(id,size,PX);
            views.setViewPadding(id,pad,pad,pad,pad);
        }
        static void header(Context c,RemoteViews v,boolean goal,int title,int add,int empty) {
            DisplayMetrics d=c.getResources().getDisplayMetrics();
            v.setViewLayoutHeight(goal?R.id.goal_header:R.id.task_header,dp(d,48),PX);
            square(v,add,dp(d,48),0);
            square(v,goal?R.id.goal_plus:R.id.task_plus,dp(d,36),dp(d,6));
            font(v,title,18,d);
            font(v,empty,16,d);
        }
        static void sizeRow(Context c,RemoteViews r) {
            DisplayMetrics d=c.getResources().getDisplayMetrics();
            int pad=dp(d,4);
            r.setViewPadding(R.id.item,0,pad,0,pad);
            square(r,R.id.mark,dp(d,48),dp(d,10));
            r.setViewPadding(R.id.label,pad,pad,dp(d,12),pad);
            font(r,R.id.label,18,d);
        }
        static void bind(Context c, RemoteViews v, int list, List<Store.Item> items) {
            RemoteViews.RemoteCollectionItems.Builder b = new RemoteViews.RemoteCollectionItems.Builder()
                .setViewTypeCount(1).setHasStableIds(true);
            for (int j=0; j<Math.min(MAX,items.size()); j++) {
                Store.Item item = items.get(j);
                b.addItem(item.id,row(c,item));
            }
            v.setRemoteAdapter(list,b.build());
        }
    }
}
