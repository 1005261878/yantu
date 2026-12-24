package cn.suishou.list;

import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.Collections;
import java.util.List;

// Pre-Android 12 launchers request rows on demand.
public final class Rows extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
        boolean goal = intent.getBooleanExtra("goal",false);
        return new RemoteViewsFactory() {
            private List<Store.Item> items = Collections.emptyList();
            public void onCreate() { onDataSetChanged(); }
            public void onDataSetChanged() { items=Store.get(Rows.this).list(goal,false,Board.MAX); }
            public void onDestroy() { items=Collections.emptyList(); }
            public int getCount() { return items.size(); }
            public RemoteViews getViewAt(int p) {
                return p<0 || p>=items.size()?null:Board.row(Rows.this,items.get(p));
            }
            public RemoteViews getLoadingView() { return null; }
            public int getViewTypeCount() { return 1; }
            public long getItemId(int p) { return p<0 || p>=items.size()?-1:items.get(p).id; }
            public boolean hasStableIds() { return true; }
        };
    }
}
