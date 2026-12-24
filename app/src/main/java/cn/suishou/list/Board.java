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
        if (DONE.equals(i.getAction())) {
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
        v.setEmptyView(list,empty);
        int fill = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 31) fill |= PendingIntent.FLAG_MUTABLE;
        PendingIntent tap = goal ? PendingIntent.getActivity(c,list,quick,fill)
            : PendingIntent.getBroadcast(c,list,new Intent(c,Board.class).setAction(DONE),fill);
        v.setPendingIntentTemplate(list,tap);
        if (Build.VERSION.SDK_INT >= 31) {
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
        int hit = item.goal ? R.id.item : R.id.mark;
        r.setContentDescription(hit,(item.goal?"编辑目标，":"完成待办，")+item.label);
        r.setOnClickFillInIntent(hit,new Intent().putExtra("id",item.id));
        return r;
    }
    @android.annotation.TargetApi(31)
    private static final class Modern {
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
