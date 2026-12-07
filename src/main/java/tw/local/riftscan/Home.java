package tw.local.riftscan;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.widget.*;
import java.util.concurrent.Executors;

public class Home extends Activity {
    final Voice preview=new Voice(); TextView result;
    final java.util.concurrent.ExecutorService worker=Executors.newSingleThreadExecutor();
    void label(LinearLayout p,String text,int size){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setPadding(0,12,0,12);p.addView(v);
    }
    public void onCreate(Bundle state){
        super.onCreate(state);
        ScrollView scroll=new ScrollView(this); LinearLayout p=new LinearLayout(this);
        p.setOrientation(1);p.setPadding(40,64,40,40);scroll.addView(p);setContentView(scroll);
        label(p,getString(R.string.app_name)+" "+version(),26); Options.add(this,p); Opacity.settings(this,p);
        label(p,"自動擷取時，開記分板停留數秒，關閉後查看提示。復盤根據取樣規則整理，血量、兵線、復活與裝備格皆為估算。打開記分板可更新兩坑倒數及你的英雄。按住浮窗文字即可拖曳，放開會記住位置。",17);
        Button settings=new Button(this);settings.setText("開啟無障礙設定");p.addView(settings);
        settings.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
                CheckBox voice=new CheckBox(this);voice.setText("中文語音提醒（離線）");
        voice.setChecked(getSharedPreferences("scan",0).getBoolean("voice",true));p.addView(voice);
        voice.setOnCheckedChangeListener((v,on)->getSharedPreferences("scan",0).edit().putBoolean("voice",on).apply());
        Button demo=new Button(this);demo.setText("試聽上半河道提醒");p.addView(demo);
        demo.setOnClickListener(v->{if(!preview.play(this,3))Toast.makeText(this,"播放失敗，請檢查媒體音量",Toast.LENGTH_SHORT).show();});
        label(p,"播報新出現的敵方紅點，河道提醒插眼，野區提醒掃眼。每次至少間隔 6 秒，同區 20 秒。開記分板找敵方重擊，再比對小地圖頭像。打野語音優先，最快間隔 3.5 秒。無法確認實際眼位。需啟用無障礙和紅點提醒，並關閉完全不擷取。",15);
        label(p,"龍團分析｜倒數 60 秒內，比較龍坑附近連續出現的標記。自動擷取時，輕點浮窗輪流切換上坑、下坑、未指定，未指定會並列兩側。首龍依 6:00 估算，後續請開記分板同步。未露面、血量、重擊冷卻與眼位都需自行確認。",15); Button pitDemo=new Button(this);pitDemo.setText("試聽龍團風險");pitDemo.setOnClickListener(v->preview.play(this,19));p.addView(pitDemo); CheckBox privacy=new CheckBox(this);privacy.setText("完全不擷取遊戲畫面");
        privacy.setChecked(getSharedPreferences("scan",0).getBoolean("noCapture",true));p.addView(privacy);
        label(p,"不擷取模式會嘗試讀取系統時鐘文字。若遊戲未提供，點遊戲浮窗同步時間；每局重新同步。關閉此選項可在手機上自動辨識時鐘與記分板。",15);
        privacy.setOnCheckedChangeListener((v,on)->getSharedPreferences("scan",0).edit().putBoolean("noCapture",on).apply());
        CheckBox marks=new CheckBox(this);marks.setText("上中下路紅點、站位與集結提醒（自動擷取時）");
        marks.setChecked(getSharedPreferences("scan",0).getBoolean("mapAlerts",true));p.addView(marks);
        marks.setOnCheckedChangeListener((v,on)->getSharedPreferences("scan",0).edit().putBoolean("mapAlerts",on).apply());
        Button side=new Button(this);side.setText("設定龍坑位於哪側河道");p.addView(side);
        side.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("依本局小地圖方向")
            .setSingleChoiceItems(new String[]{"未指定：並列兩側標記","龍坑在上半河道","龍坑在下半河道"},
            getSharedPreferences("scan",0).getInt("dragonSide",0),(dialog,index)->{getSharedPreferences("scan",0).edit().putInt("dragonSide",index).apply();dialog.dismiss();}).show());
        Button mine=new Button(this);mine.setText("指定我的英雄（記分板沒認出時）");p.addView(mine);
        mine.setOnClickListener(v->{
            android.content.SharedPreferences prefs=getSharedPreferences("scan",0);
            String allyLine="";
            for(String line:prefs.getString("boardReport","").split("\\n"))if(line.startsWith("我方　"))allyLine=line.substring(3);
            java.util.ArrayList<String> choices=new java.util.ArrayList<>();choices.add("依記分板反白列");
            for(String name:allyLine.split("、"))if(!name.isEmpty()&&!name.equals("待確認")&&!choices.contains(name))choices.add(name);
            if(choices.size()==1){Toast.makeText(this,"請先在本局開啟記分板讀取我方陣容",Toast.LENGTH_SHORT).show();return;}
            new android.app.AlertDialog.Builder(this).setTitle("我的英雄").setItems(choices.toArray(new String[0]),
                (dialog,index)->prefs.edit().putString("myHero",index==0?"":choices.get(index)).apply()).show();
        });
        Button opponent=new Button(this);opponent.setText("指定本局對線對手");p.addView(opponent);
        opponent.setOnClickListener(v->{
            android.content.SharedPreferences prefs=getSharedPreferences("scan",0);
            String report=prefs.getString("boardReport","");
            String enemyLine="";
            for(String line:report.split("\\n"))if(line.startsWith("敵方　"))enemyLine=line.substring(3);
            java.util.ArrayList<String> choices=new java.util.ArrayList<>();choices.add("自動（聚焦模式看小地圖同路對手，否則用記分板同列）");
            for(String name:enemyLine.split("、"))if(!name.isEmpty()&&!name.equals("待確認")&&!choices.contains(name))choices.add(name);
            if(choices.size()==1){Toast.makeText(this,"請先在本局開啟記分板讀取敵方陣容",Toast.LENGTH_SHORT).show();return;}
            new android.app.AlertDialog.Builder(this).setTitle("實際對線英雄").setItems(choices.toArray(new String[0]),
                (dialog,index)->prefs.edit().putString("opponent",index==0?"":choices.get(index)).apply()).show();
        });
        Button photo=new Button(this);photo.setText("從記分板截圖讀名");p.addView(photo);
        photo.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,1);});
        result=new TextView(this);result.setTextSize(17);p.addView(result);
    }
    String version(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "";}}
    public void onResume(){super.onResume();result.setText(getSharedPreferences("scan",0).getString("last","等待第一張記分板。"));}
    public void onActivityResult(int request,int code,Intent data){
        super.onActivityResult(request,code,data);
        if(request!=1||code!=RESULT_OK||data==null||data.getData()==null)return;
        result.setText("正在讀取記分板…");
        worker.submit(()->{try{
            Bitmap im=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),data.getData()),(d,i,s)->{d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); if(i.getSize().getWidth()>3000)d.setTargetSize(3000,i.getSize().getHeight()*3000/i.getSize().getWidth());});
            try(Names names=new Names(this)){im=GameFrame.normalize(im,names);String base=names.read(im);BoardStats st=BoardStats.read(names,im,base);String report=base+"\n"+st.summary()+"\n"+st.advice;getSharedPreferences("scan",0).edit().putString("last",report).apply();runOnUiThread(()->result.setText(report));}
            finally{im.recycle();}
        }catch(Exception e){runOnUiThread(()->result.setText("無法讀取這張截圖。"));}});
    }
    public void onDestroy(){preview.stop();worker.shutdown();super.onDestroy();}
}












