package tw.local.riftscan;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;
import java.util.List;

/**
 * 浮窗左邊的小雷達：以我為中心放大小地圖，畫敵我位置、消失敵人的推估位置（空心圈）、
 * 建議撤退方向（綠色箭頭）與開戰地點（黃色）。看一眼就知道往哪退、往哪支援。
 */
final class Radar extends Drawable {
    /** 以我為中心顯示小地圖上 ±VIEW px 的範圍。 */
    static final int VIEW=110;
    private final int size;
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG),line=new Paint(Paint.ANTI_ALIAS_FLAG);
    private MapAlerts.Mark me,fight;
    private List<MapAlerts.Mark> red=new ArrayList<>(),blue=new ArrayList<>(),ghosts=new ArrayList<>();
    private double rx,ry;
    private int level;

    Radar(int sizePx){size=sizePx;line.setStyle(Paint.Style.STROKE);line.setStrokeCap(Paint.Cap.ROUND);setBounds(0,0,size,size);}

    /** 回傳畫面有沒有變（沒變就不用重畫）。 */
    boolean set(Focus f,int level){
        MapAlerts.Mark m=f.me;
        boolean show=f.go!=null&&!f.go.isEmpty()&&level>=2;
        double nrx=show?f.rx:0,nry=show?f.ry:0;
        boolean same=m==me&&f.seenRed==red&&f.ghosts==ghosts&&f.fightAt==fight&&nrx==rx&&nry==ry&&level==this.level;
        me=m;red=f.seenRed;blue=f.seenBlue;ghosts=f.ghosts;fight=f.fightAt;rx=nrx;ry=nry;this.level=level;
        if(!same)invalidateSelf();
        return !same;
    }

    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}

    private float sx(double x){return (float)((x-me.x+VIEW)*size/(2.0*VIEW));}
    private float sy(double y){return (float)((y-me.y+VIEW)*size/(2.0*VIEW));}
    private boolean inside(MapAlerts.Mark m){return Math.abs(m.x-me.x)<=VIEW&&Math.abs(m.y-me.y)<=VIEW;}

    @Override public void draw(Canvas c){
        Rect b=getBounds();
        c.save();c.translate(b.left,b.top);
        float r=size/12f,dot=size/22f;
        fill.setColor(level>=3?0xcc5a1010:level==2?0xcc4a3a10:0xaa101418);
        c.drawRoundRect(0,0,size,size,r,r,fill);
        if(me==null){c.restore();return;}
        c.save();c.clipRect(0,0,size,size);
        // 我方基地方向（淡色）
        line.setStrokeWidth(size/60f);line.setColor(0x5539d353);
        c.drawLine(sx(me.x),sy(me.y),sx(me.x+(Focus.HOME.x-me.x)*.25),sy(me.y+(Focus.HOME.y-me.y)*.25),line);
        fill.setColor(0xff3b8cff);
        for(MapAlerts.Mark m:blue)if(inside(m)&&Focus.dist(m,me)>12)c.drawCircle(sx(m.x),sy(m.y),dot,fill);
        fill.setColor(0xffff4040);
        for(MapAlerts.Mark m:red)if(inside(m))c.drawCircle(sx(m.x),sy(m.y),dot*1.15f,fill);
        line.setColor(0xffff7070);line.setStrokeWidth(size/70f);
        line.setPathEffect(new DashPathEffect(new float[]{size/30f,size/40f},0));
        for(MapAlerts.Mark m:ghosts)if(inside(m))c.drawCircle(sx(m.x),sy(m.y),dot*1.6f,line);
        line.setPathEffect(null);
        if(fight!=null){
            fill.setColor(0xffffd23c);
            if(inside(fight))c.drawCircle(sx(fight.x),sy(fight.y),dot*1.8f,fill);
            else{double a=Math.atan2(fight.y-me.y,fight.x-me.x);arrow(c,a,size*.30f,size*.46f,0xffffd23c);}
        }
        if(rx!=0||ry!=0)arrow(c,Math.atan2(ry,rx),size*.06f,size*.40f,0xff39ff6a);
        line.setColor(0xff39ff6a);line.setStrokeWidth(size/40f);
        c.drawCircle(sx(me.x),sy(me.y),dot*1.5f,line);
        c.restore();c.restore();
    }

    private void arrow(Canvas c,double a,float from,float to,int color){
        float cx=size/2f,cy=size/2f,cos=(float)Math.cos(a),sin=(float)Math.sin(a);
        line.setColor(color);line.setStrokeWidth(size/22f);
        float ex=cx+cos*to,ey=cy+sin*to;
        c.drawLine(cx+cos*from,cy+sin*from,ex,ey,line);
        float h=size/9f;
        Path p=new Path();p.moveTo(ex+cos*h*.4f,ey+sin*h*.4f);
        p.lineTo(ex-cos*h*.6f-sin*h*.6f,ey-sin*h*.6f+cos*h*.6f);
        p.lineTo(ex-cos*h*.6f+sin*h*.6f,ey-sin*h*.6f-cos*h*.6f);p.close();
        fill.setColor(color);c.drawPath(p,fill);
    }

    @Override public void setAlpha(int a){fill.setAlpha(a);line.setAlpha(a);}
    @Override public void setColorFilter(ColorFilter f){fill.setColorFilter(f);line.setColorFilter(f);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
