package cn.suishou.list;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public final class EntryActivity extends Ui {
    private EditText input;
    private long id;
    private boolean goal;
    private boolean committed;
    @Override protected void onCreate(Bundle state) {
        long completeId=getIntent().getLongExtra(Board.COMPLETE_TASK,0);
        long check=getIntent().getLongExtra(Board.CHECK,0);
        boolean arrive=getIntent().getBooleanExtra(Flight.ARRIVE,false);
        if(check>0)setTheme(android.R.style.Theme_NoDisplay);
        else if(completeId>0||arrive)setTheme(R.style.Flight);
        super.onCreate(state);
        if(arrive){Flight.show(this,true);return;}
        if(check>0){
            Store.get(this).setCheckin(check,getIntent().getStringExtra("day"),
                    getIntent().getBooleanExtra("checked",true));
            Board.refresh(this);
            finish();
            return;
        }
        if(completeId>0) {
            Store.Item old=Store.get(this).find(completeId);
            if(old==null||old.closed||old.goal){finish();return;}
            Store.get(this).close(completeId,false,true);
            Board.completed(this,getIntent().getIntExtra(Board.WIDGET,0),old);
            Flight.show(this,false);
            return;
        }
        setFinishOnTouchOutside(true);
        id=getIntent().getLongExtra("id",0);
        Store.Item item=id==0 ? null : Store.get(this).find(id);
        if (id!=0 && item==null) { finish(); return; }
        goal=item!=null?item.goal:getIntent().getBooleanExtra("goal",false);
        String title=(item==null?"添加":"编辑")+(goal?"长期目标":"近期待办");
        setTitle(title);
        int color=goal?BROWN:GREEN;
        LinearLayout sheet=box(false);
        sheet.setPadding(dp(20),dp(18),dp(20),dp(16));
        sheet.addView(text(title,20,color,true));
        gap(sheet,12);
        input=new EditText(this);
        input.setId(android.R.id.edit);
        input.setHint(goal?"例如，一个月内提升 AI 编程能力":"例如，今晚买两个苹果");
        input.setTextSize(20);
        input.setTextColor(INK);
        input.setHintTextColor(MUTED);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|
                InputType.TYPE_TEXT_FLAG_IME_MULTI_LINE);
        input.setHorizontallyScrolling(false);
        input.setTypeface(Board.face(this));
        input.setMaxLines(4);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        input.setImeOptions(EditorInfo.IME_ACTION_DONE|EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        if(item!=null) {
            input.setText(item.label);
            input.setSelection(input.length());
        }
        input.setOnEditorActionListener((v,action,key)->{
            if(action==EditorInfo.IME_ACTION_DONE || (key!=null && key.getKeyCode()==KeyEvent.KEYCODE_ENTER
                    && key.getAction()==KeyEvent.ACTION_DOWN)) { save(); return true; }
            return false;
        });
        sheet.addView(input,-1,-2);
        gap(sheet,12);
        if(item!=null && goal && !item.closed) {
            sheet.addView(action("达成目标",BROWN,PEACH,v->confirmGoal()),-1,-2);
            gap(sheet,8);
        }
        LinearLayout buttons=box(true);
        if(item!=null) {
            buttons.addView(action("删除",RED,0,v->new AlertDialog.Builder(this)
                .setTitle("永久删除这条记录？").setMessage("删除后无法恢复。")
                .setNegativeButton("取消",null).setPositiveButton("删除",(d,w)->{
                    Store.get(this).delete(id); Board.refresh(this); finish();
                }).show()));
        }
        flex(buttons,new TextView(this));
        buttons.addView(action("取消",MUTED,0,v->finish()));
        gap(buttons,6);
        buttons.addView(action("保存",PAPER,color,v->save()),dp(80),-2);
        sheet.addView(buttons,-1,-2);
        setContentView(sheet);
        getWindow().setLayout(Math.min(dp(480),getResources().getDisplayMetrics().widthPixels-dp(32)),-2);
        input.requestFocus();
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(focus && input!=null && input.hasFocus()) {
            input.post(()->getSystemService(InputMethodManager.class).showSoftInput(input,InputMethodManager.SHOW_IMPLICIT));
        }
    }
    private void confirmGoal() {
        if(committed) return;
        Store.Item item=Store.get(this).find(id);
        if(item==null || !item.goal || item.closed) {finish();return;}
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(input.getWindowToken(),0);
        input.clearFocus();
        String message="目标将从桌面移除，打卡记录保留。可在已完成与归档中恢复。";
        if(!item.label.equals(input.getText().toString())) message+="\n未保存的文字修改不会生效。";
        new AlertDialog.Builder(this).setTitle("确认达成目标？").setMessage(message)
            .setNegativeButton("取消",null).setPositiveButton("确认达成",(d,w)->{
                if(committed) return;
                try {
                    Store.get(this).close(id,true,true);
                } catch(android.database.SQLException e) {
                    Toast.makeText(this,"操作失败，请稍后重试",Toast.LENGTH_LONG).show();
                    return;
                }
                committed=true;
                Board.refresh(this);
                finish();
            }).show();
    }
    private void save() {
        if(committed) return;
        String label=input.getText().toString().replaceAll("^[\\s\\u200B]+|[\\s\\u200B]+$","");
        if(label.isEmpty()){input.setError("请先写点内容");return;}
        try {
            Store.get(this).save(id,goal,label);
        } catch(android.database.SQLException e) {
            Toast.makeText(this,"保存失败，请检查可用空间",Toast.LENGTH_LONG).show();
            return;
        }
        committed=true;
        int widget=getIntent().getIntExtra(Board.WIDGET,0);
        if(id==0 && goal)Board.newest(this,widget);
        Board.refresh(this);
        if(id==0 && !goal && widget!=0)Flight.afterSave(this);
        finish();
    }
}
