package cn.suishou.list;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.List;

public final class MainActivity extends Ui {
    private static final String SETUP="长按桌面空白处，打开「小组件」或「窗口小工具」，把「桌面随手清单·燕途」拖到空白页。长按组件，拖动边框调整大小。";
    private boolean history;
    private LinearLayout tabs,body;
    private ScrollView scroll;
    private Boolean focusGoal;
    private Store db;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db=Store.get(this);
        if(state!=null) history=state.getBoolean("history");
        else readIntent(getIntent());
        LinearLayout root=box(false);
        root.setFitsSystemWindows(true);
        LinearLayout header=box(true);
        header.setPadding(dp(18),dp(14),dp(12),dp(12));
        flex(header,text("燕途",25,INK,true));
        header.addView(action("添加到桌面",GREEN,SOFT,v->pin()));
        root.addView(header,-1,-2);
        tabs=box(true);
        tabs.setPadding(dp(14),0,dp(14),dp(8));
        root.addView(tabs,-1,-2);
        scroll=new ScrollView(this);
        body=box(false);
        body.setPadding(dp(14),dp(6),dp(14),dp(32));
        scroll.addView(body,-1,-2);
        root.addView(scroll,-1,-1);
        setContentView(root);
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("history",history);
        super.onSaveInstanceState(state);
    }
    private void readIntent(Intent i) {
        if(i.hasExtra("goal")) {
            history=false;
            focusGoal=i.getBooleanExtra("goal",false);
        }
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        readIntent(i);
    }
    @Override protected void onResume() {
        super.onResume();
        render();
        Board.refresh(this);
    }
    private void pin() {
        AppWidgetManager m=AppWidgetManager.getInstance(this);
        if(android.os.Build.VERSION.SDK_INT >= 26 && m.isRequestPinAppWidgetSupported() && m.requestPinAppWidget(
                new ComponentName(this,Board.class),null,null)) return;
        new AlertDialog.Builder(this).setTitle("添加到桌面")
            .setMessage(SETUP)
            .setPositiveButton("知道了",null).show();
    }
    private void render() {
        tabs.removeAllViews();
        body.removeAllViews();
        tab(false,"当前清单");
        gap(tabs,6);
        tab(true,"已完成与归档");
        section(false);
        gap(body,14);
        View goals=section(true);
        TextView tip=text(history?"点文字可编辑或删除，恢复后重新显示在桌面。":
            "点文字可编辑或删除，或达成长期目标。桌面点羽毛完成待办，点旗子打卡，再点一次撤销。目标每页最多两项，点箭头翻页。",14,MUTED,false);
        tip.setPadding(dp(8),dp(16),dp(8),0);
        body.addView(tip);
        if(!history) {
            TextView guide=text(SETUP,14,MUTED,false);
            guide.setPadding(dp(8),dp(10),dp(8),0);
            body.addView(guide);
        }
        if(focusGoal!=null) {
            boolean goal=focusGoal;
            focusGoal=null;
            scroll.post(()->scroll.scrollTo(0,goal?goals.getTop():0));
        }
    }
    private void tab(boolean closed,String name) {
        boolean selected=history==closed;
        TextView t=action(name,selected?PAPER:MUTED,selected?GREEN:0,v->{
            history=closed;scroll.scrollTo(0,0);render();
        });
        t.setSelected(selected);
        flex(tabs,t);
    }
    private View section(boolean goal) {
        List<Store.Item> entries=db.list(goal,history,0);
        LinearLayout card=box(false);
        round(card,PAPER,22);
        card.setPadding(dp(14),dp(10),dp(10),dp(10));
        LinearLayout heading=box(true);
        String name=history?(goal?"已达成/归档目标":"已完成待办"):(goal?"长期目标":"近期待办");
        int accent=goal?BROWN:GREEN;
        flex(heading,text(name+"  "+entries.size(),18,accent,true));
        if(!history) heading.addView(action("＋ 添加",accent,goal?PEACH:SOFT,v->edit(goal,0)));
        else heading.setMinimumHeight(dp(44));
        card.addView(heading,-1,-2);
        if(entries.isEmpty()) {
            TextView blank=text(history?"暂无记录":goal?"写下一个想坚持的目标":"记下今天或本周的事",16,MUTED,false);
            blank.setMinHeight(dp(70));
            if(!history) blank.setOnClickListener(v->edit(goal,0));
            card.addView(blank,-1,-2);
        }
        for(Store.Item item:entries) {
            View divider=new View(this);
            divider.setBackgroundColor(0xffe9eee9);
            card.addView(divider,-1,dp(1));
            LinearLayout row=box(true);
            row.setMinimumHeight(dp(56));
            TextView label=text(item.label,18,INK,false);
            label.setPadding(0,dp(14),dp(6),dp(14));
            label.setOnClickListener(v->edit(goal,item.id));
            label.setFocusable(true);
            flex(row,label);
            if(goal) {
                TextView log=action("记录",MUTED,0,v->showCheckins(item));
                log.setContentDescription("查看打卡记录，"+item.label);
                row.addView(log);
            }
            String verb=history?"恢复":goal?"达成":"完成";
            TextView button=action(verb,accent,goal?PEACH:SOFT,v->{
                if(goal && !item.closed) {
                    new AlertDialog.Builder(this).setTitle("确认达成目标？")
                        .setMessage("目标将从桌面移除，打卡记录保留。可在已完成与归档中恢复。")
                        .setNegativeButton("取消",null).setPositiveButton("确认达成",(d,w)->{
                            db.close(item.id,true,true); Board.refresh(this); render();
                        }).show();
                    return;
                }
                db.close(item.id,goal,!item.closed);
                Board.refresh(this);
                render();
            });
            button.setContentDescription(verb+"，"+item.label);
            row.addView(button);
            card.addView(row,-1,-2);
        }
        body.addView(card,-1,-2);
        return card;
    }
    private void showCheckins(Store.Item goal) {
        List<String> days=db.checkins(goal.id);
        StringBuilder message=new StringBuilder(goal.label).append("\n\n");
        if(days.isEmpty()) message.append(goal.closed?"暂无打卡记录":"暂无打卡记录。点桌面目标左侧的旗子，记下今天的进展。");
        else {
            message.append("累计打卡 ").append(days.size()).append(" 天\n");
            for(String day:days) message.append('\n').append(day);
        }
        new AlertDialog.Builder(this).setTitle("打卡记录").setMessage(message)
            .setPositiveButton("关闭",null).show();
    }
    private void edit(boolean goal,long id) {
        startActivity(new Intent(this,EntryActivity.class).putExtra("goal",goal).putExtra("id",id));
    }
}
