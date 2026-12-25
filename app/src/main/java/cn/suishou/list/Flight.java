package cn.suishou.list;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

// A short, non-interactive transparent activity. No overlay permission or frame-by-frame widget updates.
final class Flight extends View {
    static final String ARRIVE="swallowArrival";
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape=new Path();
    private final boolean arriving;
    private final Rect source;
    private final long start=SystemClock.uptimeMillis();

    private Flight(Activity host,boolean arrival,Rect source){
        super(host);arriving=arrival;this.source=source;
    }
    static boolean enabled(Activity host){
        return Settings.Global.getFloat(host.getContentResolver(),Settings.Global.ANIMATOR_DURATION_SCALE,1f)>0f;
    }
    static void show(Activity host,boolean arrival){
        if(!enabled(host)){host.finish();return;}
        Window w=host.getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(Color.TRANSPARENT);
        Flight v=new Flight(host,arrival,host.getIntent().getSourceBounds());
        host.setContentView(v);
        v.postDelayed(()->{if(!host.isFinishing()){host.finish();host.overridePendingTransition(0,0);}},1250);
    }
    static void afterSave(Activity host){
        if(!enabled(host))return;
        Intent i=new Intent(host,EntryActivity.class).putExtra(ARRIVE,true)
                .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        i.setSourceBounds(host.getIntent().getSourceBounds());
        host.startActivity(i);
        host.overridePendingTransition(0,0);
    }
    private void wing(Canvas c,float flap,int color,float tip){
        ink.setColor(color);
        shape.reset();shape.moveTo(-4,2);
        shape.quadTo(-4,flap*10,tip,flap*20);
        shape.quadTo(tip*.6f,flap*13,tip*.54f,flap*6);
        shape.quadTo(-4,0,4,1);shape.close();c.drawPath(shape,ink);
    }
    @Override protected void onDraw(Canvas c){
        float t=Math.min(1,(SystemClock.uptimeMillis()-start)/1170f);
        if(t>=1)return;
        float d=getResources().getDisplayMetrics().density,w=getWidth(),h=getHeight();
        int[] loc=new int[2];getLocationOnScreen(loc);
        float x=source==null?w*(arriving?.89f:.13f):source.exactCenterX()-loc[0];
        float y=source==null?h*(arriving?.16f:.36f):source.exactCenterY()-loc[1];
        float targetX=arriving?x-34*d:Math.min(w*.86f,x+w*.69f);
        float targetY=arriving?y+17*d:Math.max(h*.19f,Math.min(y,h*.21f));
        if(arriving){x=Math.min(w,targetX+114*d);y=targetY+65*d;}
        float u=t*(1.6f-.6f*t);
        float lift=(float)Math.sin(Math.PI*t);
        float scale=d*(.95f-.54f*u+.18f*lift);
        c.saveLayerAlpha(0,0,w,h,(int)(255*Math.min(1,Math.min(t*10,(1-t)*4))));
        c.translate(x+(targetX-x)*u,y+(targetY-y)*u-Math.min(20*d,Math.max(4*d,y-h*.155f))*lift);
        c.scale(arriving?-scale:scale,scale);
        c.rotate(-16+10*(float)Math.sin(6*t));
        float flap=(float)Math.cos(t*8*Math.PI);
        wing(c,flap*.85f,0xff548297,15);
        ink.setColor(0xff204958);
        shape.reset();shape.moveTo(-21,-2);shape.lineTo(-6,1);shape.quadTo(3,-4,8,-2);
        shape.quadTo(13,-8,17,-3);shape.lineTo(22,-2);shape.lineTo(16,0);
        shape.quadTo(8,8,-6,4);shape.lineTo(-20,12);shape.lineTo(-11,3);shape.close();
        c.drawPath(shape,ink);
        ink.setColor(0xfffdfdf7);c.drawOval(-4,1,12,5,ink);c.drawCircle(13,-3,1,ink);
        ink.setColor(0xffc15e40);c.drawOval(9,-1,15,2,ink);
        wing(c,-flap,0xff204958,-19);
        c.restore();postInvalidateOnAnimation();
    }
}
