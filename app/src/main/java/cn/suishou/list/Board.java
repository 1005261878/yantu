package cn.suishou.list;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

public final class Board extends AppWidgetProvider {
    static final String COMPLETE_TASK = "cn.suishou.list.COMPLETE_TASK";
    static final String CHECK = "checkGoal", WIDGET="widget", PAGE="cn.suishou.list.PAGE";
    static final int MAX=40;
    private static final int FIXED=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;
    private static final int PX=TypedValue.COMPLEX_UNIT_PX;
    private static final int RED=0xffa44124, GREEN=0xff286653, PAPER=0xfff9f9f3;
    private static final String DAYS="一二三四五六日";
    private static final String UNDO="cn.suishou.list.UNDO";
    private static long undoId, previousTime;
    private static int undoWidget;
    private static int undoGeneration;
    static void completed(Context c,int widget,Store.Item item){
        Context app=c.getApplicationContext();
        undoId=item.id;previousTime=item.changed;undoWidget=widget;
        int current=++undoGeneration;
        refresh(app);
        new Handler(Looper.getMainLooper()).postDelayed(()->{
            if(current!=undoGeneration||undoId==0)return;
            undoId=0;
            AppWidgetManager m=AppWidgetManager.getInstance(app);
            if(m.getAppWidgetInfo(widget)!=null) update(app,m,new int[]{widget});
        },4800);
    }

    private static SharedPreferences pages(Context c){ return c.getSharedPreferences("pages",0); }
    static void newest(Context c,int id){
        int last=Math.max(0,(Store.get(c).count(true)-1)/2);
        if(id>0)pages(c).edit().putInt("w"+id,last).apply();
    }
    static void refresh(Context c) {
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        update(c,manager,manager.getAppWidgetIds(new ComponentName(c,Board.class)));
    }
    @Override public void onUpdate(Context c,AppWidgetManager m,int[] ids){ update(c,m,ids); }
    @Override public void onDeleted(Context c,int[] ids) {
        for(int id:ids)pages(c).edit().remove("w"+id).apply();
    }
    @Override public void onAppWidgetOptionsChanged(Context c,AppWidgetManager m,int id,Bundle b){
        update(c,m,new int[]{id});
    }
    @Override public void onReceive(Context c,Intent i) {
        String action=i.getAction();
        if(UNDO.equals(action)){
            long id=i.getLongExtra("id",0);
            // The explicit immutable action can still restore the item if the process was reclaimed.
            if(id>0)Store.get(c).undoTask(id,i.getLongExtra("changed",System.currentTimeMillis()));
            undoId=0;
            refresh(c);
        }else if(PAGE.equals(action)){
            int id=i.getIntExtra(WIDGET,0);
            pages(c).edit().putInt("w"+id,i.getIntExtra("to",0)).apply();
            update(c,AppWidgetManager.getInstance(c),new int[]{id});
        }else if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)||Intent.ACTION_DATE_CHANGED.equals(action)
                ||Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)){
            refresh(c);
        }else super.onReceive(c,i);
    }
    static List<Store.Item> items(Context c,int id,boolean goal){
        if(!goal)return Store.get(c).list(false,false,MAX);
        List<Store.Item> all=Store.get(c).goals();
        int first=page(c,id,all.size())*2;
        return all.subList(first,Math.min(first+2,all.size()));
    }
    private static int page(Context c,int id,int count){
        int wanted=pages(c).getInt("w"+id,0);
        int pos=Math.max(0,Math.min(wanted,(count-1)/2));
        if(pos!=wanted)pages(c).edit().putInt("w"+id,pos).apply();
        return pos;
    }
    static Typeface face(Context c){
        return Build.VERSION.SDK_INT>=26?c.getResources().getFont(R.font.wenkai):Typeface.SERIF;
    }
    private static void update(Context c,AppWidgetManager m,int[] ids) {
        if(ids.length==0)return;
        Store db=Store.get(c);
        int tasks=db.count(false),goals=db.count(true);
        DisplayMetrics d=c.getResources().getDisplayMetrics();
        // Keep the whole image set well below the host's bitmap budget, even on small screens.
        float scale=Math.min(1.65f,Math.min(d.density,Math.min(d.widthPixels,d.heightPixels)/370f));
        List<Store.Item> active=items(c,ids[0],false);
        TextPaint pen=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        pen.setTypeface(face(c));pen.setLetterSpacing(.022f);
        pen.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,20,d)/d.density);
        float longest=0;
        for(Store.Item item:active) longest=Math.max(longest,pen.measureText(item.label));
        for(int id:ids){
            RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.board);
            boolean showUndo=id==undoWidget&&undoId!=0;
            v.setViewVisibility(R.id.undo,showUndo?View.VISIBLE:View.GONE);
            if(showUndo){
                Intent restore=new Intent(c,Board.class).setAction(UNDO)
                        .setData(Uri.parse("suishou://undo/"+id)).putExtra("id",undoId).putExtra("changed",previousTime);
                v.setOnClickPendingIntent(R.id.undo,PendingIntent.getBroadcast(c,id,restore,FIXED));
                if(Build.VERSION.SDK_INT>=31)size(c,v,R.id.undo,60,48,0);
                font(c,v,R.id.undo,15);
            }
            List<Store.Item> current=items(c,id,true);
            int[] masks=new int[current.size()];
            for(int i=0;i<masks.length;i++)masks[i]=db.weekMask(current.get(i).id);
            boolean narrow=longest+58>(textWidth(c,id)+107)*.68f;
            v.setImageViewBitmap(R.id.sky,Scenery.sky(Math.round(368*scale),Math.round(296*scale),tasks,narrow));
            v.setImageViewBitmap(R.id.hills,Scenery.mountains(Math.round(368*scale),Math.round(94*scale),masks));
            v.setImageViewBitmap(R.id.task_water,Scenery.watermark(156,176,false,face(c)));
            v.setImageViewBitmap(R.id.goal_water,Scenery.watermark(116,130,true,face(c)));
            int last=Math.max(0,(goals-1)/2),pos=page(c,id,goals);
            v.setTextViewText(R.id.pages,(pos+1)+" / "+(last+1));
            v.setViewVisibility(R.id.pages,last>0?View.VISIBLE:View.GONE);
            arrow(c,v,id,R.id.prev,pos-1,pos>0,last);
            arrow(c,v,id,R.id.next,pos+1,pos<last,last);
            if(Build.VERSION.SDK_INT>=31){
                int height=m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,480);
                int footer=Math.max(48,Math.min(94,height-424));
                v.setViewLayoutHeight(R.id.footer,dp(c,footer),PX);
                // Reserve a little extra space before dividing the remaining height by weight.
                v.setViewLayoutHeight(R.id.goal_area,dp(c,17),PX);
                size(c,v,R.id.task_water,78,88,0);
                size(c,v,R.id.goal_water,58,65,0);
                size(c,v,R.id.prev,44,46,0);size(c,v,R.id.next,44,46,0);
                font(c,v,R.id.prev,26);font(c,v,R.id.next,26);font(c,v,R.id.pages,12);
            }
            bind(c,v,id,false,active,tasks);
            bind(c,v,id,true,current,goals);
            m.updateAppWidget(id,v);
        }
        if(Build.VERSION.SDK_INT<31){
            m.notifyAppWidgetViewDataChanged(ids,R.id.task_list);
            m.notifyAppWidgetViewDataChanged(ids,R.id.goal_list);
        }
    }
    private static void arrow(Context c,RemoteViews v,int id,int button,int to,boolean active,int last){
        v.setViewVisibility(button,last>0?View.VISIBLE:View.GONE);
        v.setTextColor(button,active?0xff1b312d:0x501b312d);
        Intent i=new Intent(c,Board.class).setAction(PAGE).setData(Uri.parse("suishou://page/"+id+"/"+button))
            .putExtra(WIDGET,id).putExtra("to",to);
        v.setOnClickPendingIntent(button,active?PendingIntent.getBroadcast(c,button,i,FIXED):null);
    }
    private static void bind(Context c,RemoteViews v,int id,boolean goal,List<Store.Item> entries,int count){
        int list=goal?R.id.goal_list:R.id.task_list, title=goal?R.id.goal_title:R.id.task_title;
        int add=goal?R.id.goal_add:R.id.task_add, empty=goal?R.id.goal_empty:R.id.task_empty;
        String name=goal?"长期目标":"近期待办";
        v.setContentDescription(title,"管理"+name+"，共"+count+"项");
        v.setOnClickPendingIntent(title,PendingIntent.getActivity(c,title,new Intent(c,MainActivity.class)
            .putExtra("goal",goal).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),FIXED));
        Intent quick=new Intent(c,EntryActivity.class).setData(Uri.parse("suishou://entry/"+id+"/"+list))
            .putExtra("goal",goal).putExtra(WIDGET,id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION);
        PendingIntent insert=PendingIntent.getActivity(c,add,quick,FIXED);
        v.setOnClickPendingIntent(add,insert);v.setOnClickPendingIntent(empty,insert);
        v.setTextViewText(empty,goal?"写下想坚持的目标":"记下今天或本周的事");
        v.setEmptyView(list,empty);
        int fill=PendingIntent.FLAG_UPDATE_CURRENT;
        if(Build.VERSION.SDK_INT>=31)fill|=PendingIntent.FLAG_MUTABLE;
        v.setPendingIntentTemplate(list,PendingIntent.getActivity(c,list,quick,fill));
        if(Build.VERSION.SDK_INT>=31){
            size(c,v,add,48,48,11);size(c,v,title,48,48,0);font(c,v,empty,16);
            v.setViewPadding(list,dp(c,8),dp(c,goal?2:8),dp(c,49),dp(c,3));
            Modern.bind(c,v,id,list,entries);
        }else{
            Intent source=new Intent(c,Rows.class).setData(Uri.parse("suishou://list/"+id+"/"+list))
                    .putExtra("goal",goal).putExtra(WIDGET,id);
            v.setRemoteAdapter(list,source);
        }
    }
    private static int dp(Context c,int value){return Math.round(c.getResources().getDisplayMetrics().density*value);}
    private static void font(Context c,RemoteViews v,int id,int sp){
        v.setTextViewTextSize(id,PX,TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP,sp,c.getResources().getDisplayMetrics()));
    }
    @android.annotation.TargetApi(31)
    private static void size(Context c,RemoteViews v,int id,int w,int h,int pad){
        v.setViewLayoutWidth(id,dp(c,w),PX);v.setViewLayoutHeight(id,dp(c,h),PX);
        int p=dp(c,pad);v.setViewPadding(id,p,p,p,p);
    }
    // The launcher inflates RemoteViews in a restricted context and may ignore packaged fonts.
    // Only the glyphs are rasterized. The containing view retains the text for accessibility.
    static int textWidth(Context c,int widget) {
        Bundle opts=AppWidgetManager.getInstance(c).getAppWidgetOptions(widget);
        int width=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,320);
        DisplayMetrics dm=c.getResources().getDisplayMetrics();
        return Math.max(80,Math.min(width,Math.round(dm.widthPixels/dm.density)-24)-107);
    }
    private static int script(Context c, RemoteViews r, Store.Item item, int available, int count) {
        DisplayMetrics dm=c.getResources().getDisplayMetrics();
        float sp=TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,20,dm)/dm.density;
        int lines=item.goal||Build.VERSION.SDK_INT<31?1:2;
        // Keep the complete list below the RemoteViews bitmap cap even for 40 long rows.
        double pixels=(double)dm.widthPixels*dm.heightPixels*.72;
        float scale=(float)Math.min(3,Math.sqrt(pixels/(Math.max(count,3)*available*sp*1.6*lines)));
        TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(face(c));paint.setColor(0xff19363c);
        if(!item.goal)paint.setShadowLayer(1.5f*scale,0,0,0xc0f9f9f3);
        paint.setTextSize(sp*scale);paint.setLetterSpacing(.022f);
        int max=Math.max(1,Math.round(available*scale));
        int wide=Math.min(max,(int)Math.ceil(Layout.getDesiredWidth(item.label,paint))+3);
        StaticLayout linesOfText=StaticLayout.Builder.obtain(item.label,0,item.label.length(),paint,wide)
            .setIncludePad(false).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).build();
        int high=Math.max(linesOfText.getHeight()+2,Math.round(sp*scale*1.25f*linesOfText.getLineCount()));
        Bitmap ink=Bitmap.createBitmap(wide,high,Bitmap.Config.ARGB_8888);
        ink.setDensity(Bitmap.DENSITY_NONE);
        Canvas canvas=new Canvas(ink);
        canvas.translate(0,(high-linesOfText.getHeight())*.5f);
        linesOfText.draw(canvas);
        r.setImageViewBitmap(R.id.script,ink);
        int height=Math.round(high*dm.density/scale);
        if(Build.VERSION.SDK_INT>=31) r.setViewLayoutHeight(R.id.script,height,PX);
        return height;
    }
    static RemoteViews row(Context c,Store.Item item,int index,int available,int count){
        RemoteViews r=new RemoteViews(c.getPackageName(),item.goal?R.layout.goal:R.layout.task);
        int textHeight=script(c,r,item,available,count);
        if(Build.VERSION.SDK_INT>=31){
            int pad=dp(c,item.goal?2:4);
            r.setViewPadding(R.id.item,0,pad,0,pad);
            size(c,r,R.id.mark,48,48,12);
            if(item.goal)size(c,r,R.id.week,172,24,0);
            else r.setViewLayoutHeight(R.id.label,Math.max(textHeight,dp(c,48)),PX);
        }
        int edit=item.goal?R.id.goal_text:R.id.label;
        r.setContentDescription(edit,(item.goal?"编辑目标，":"编辑待办，")+item.label);
        r.setOnClickFillInIntent(edit,new Intent().putExtra("id",item.id));
        if(!item.goal){
            r.setContentDescription(R.id.mark,"完成待办，"+item.label);
            r.setOnClickFillInIntent(R.id.mark,new Intent().putExtra(COMPLETE_TASK,item.id));
        }else{
            int mask=Store.get(c).weekMask(item.id),today=Store.todayIndex();
            boolean done=(mask&(1<<today))!=0;
            int color=index==0?RED:GREEN;
            r.setImageViewBitmap(R.id.week,days(color,mask,today));
            r.setImageViewBitmap(R.id.mark,flag(color,done));
            r.setContentDescription(edit,"编辑目标，"+item.label+"，本周打卡"+Integer.bitCount(mask)+"天");
            r.setContentDescription(R.id.mark,(done?"撤销今天打卡，":"今天打卡，")+item.label);
            r.setOnClickFillInIntent(R.id.mark,new Intent().putExtra(CHECK,item.id)
                .putExtra("day",Store.today()).putExtra("checked",!done));
        }
        return r;
    }
    private static Bitmap days(int color,int mask,int today){
        Bitmap b=Bitmap.createBitmap(344,48,Bitmap.Config.ARGB_8888);
        b.setDensity(Bitmap.DENSITY_NONE);
        Canvas c=new Canvas(b);c.scale(2,2);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setTextSize(12);p.setTextAlign(Paint.Align.CENTER);
        for(int i=0;i<7;i++){
            float x=11+i*25;
            if(i==today){
                p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.35f);p.setColor(color);c.drawCircle(x,12,10.6f,p);
            }
            boolean done=(mask&(1<<i))!=0;
            p.setStyle(Paint.Style.FILL);
            if(done){p.setColor(color);c.drawCircle(x,12,8.6f,p);}
            p.setColor(done?PAPER:i==today?color:0xff586e67);
            c.drawText(DAYS.substring(i,i+1),x,12-(p.ascent()+p.descent())*.5f,p);
        }
        return b;
    }
    private static Bitmap flag(int color,boolean done){
        Bitmap b=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888);
        b.setDensity(Bitmap.DENSITY_NONE);
        Canvas c=new Canvas(b);c.scale(3,3);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);p.setColor(color);p.setStrokeWidth(1.8f);
        p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);
        p.setStyle(done?Paint.Style.FILL_AND_STROKE:Paint.Style.STROKE);
        Path f=new Path();f.moveTo(4,4);f.quadTo(8,1,12,4);f.quadTo(16,7,21,4);
        f.lineTo(21,15);f.quadTo(16,18,12,15);f.quadTo(8,12,4,15);f.close();
        c.drawPath(f,p);c.drawLine(4,3,4,22,p);return b;
    }
    @android.annotation.TargetApi(31)
    private static final class Modern {
        static void bind(Context c,RemoteViews v,int widget,int list,List<Store.Item> items){
            RemoteViews.RemoteCollectionItems.Builder builder=new RemoteViews.RemoteCollectionItems.Builder()
                .setViewTypeCount(1).setHasStableIds(true);
            int available=textWidth(c,widget);
            for(int j=0;j<items.size();j++)builder.addItem(items.get(j).id,row(c,items.get(j),j,available,items.size()));
            v.setRemoteAdapter(list,builder.build());
        }
    }
}
