package tw.local.riftscan;
import android.content.SharedPreferences;
import android.widget.*;
final class Opacity {
 static int alpha(int transparency){return Math.round(255*(100-Math.max(0,Math.min(100,transparency)))/100f);}
 static void apply(TextView v,SharedPreferences p){
  v.setBackgroundColor((alpha(p.getInt("bgClear",40))<<24)|0x202532);
  v.setTextColor((alpha(Math.min(70,p.getInt("textClear",0)))<<24)|0xffffff);
 }
 static void settings(Home h,LinearLayout root){
  SharedPreferences p=h.getSharedPreferences("scan",0);
  h.label(root,"浮窗透明度",19);
  LinearLayout box=new LinearLayout(h);box.setPadding(24,24,24,24);box.setGravity(17);
  box.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xff245856,0xff839974,0xff455976}));
  TextView sample=new TextView(h);sample.setText("龍坑 25 秒　可見友 3 敵 2\n留意側翼與敵方打野");sample.setTextSize(13);sample.setPadding(14,8,14,8);
  box.addView(sample);root.addView(box,-1,-2);apply(sample,p);
  SeekBar bg=slider(h,root,p,sample,"bgClear","背景",100,40);
  SeekBar fg=slider(h,root,p,sample,"textClear","文字",70,0);
  Button reset=new Button(h);reset.setText("還原預設透明度");reset.setOnClickListener(v->{bg.setProgress(40);fg.setProgress(0);});root.addView(reset);
 }
 static SeekBar slider(Home h,LinearLayout root,SharedPreferences p,TextView sample,String key,String title,int max,int def){
  TextView t=new TextView(h);t.setTextSize(16);root.addView(t);
  SeekBar s=new SeekBar(h);s.setMax(max);s.setProgress(p.getInt(key,def));s.setContentDescription(title+"透明度");root.addView(s,-1,-2);
  t.setText(title+"透明度　"+s.getProgress()+"%");
  s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar b,int n,boolean user){t.setText(title+"透明度　"+n+"%");p.edit().putInt(key,n).apply();apply(sample,p);}
   public void onStartTrackingTouch(SeekBar b){}
   public void onStopTrackingTouch(SeekBar b){}
  });return s;
 }
}
