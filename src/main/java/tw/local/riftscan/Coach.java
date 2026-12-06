package tw.local.riftscan;
import android.app.*;
import android.content.*;
import android.database.*;
import android.database.sqlite.*;
import android.graphics.*;
import android.widget.*;
import java.util.*;
import java.io.*;
import java.util.concurrent.*;
final class Coach {
 static final ExecutorService io=Executors.newSingleThreadExecutor();
 static final class Store extends SQLiteOpenHelper{
  Store(Context c){super(c,"coach30.db",null,1);}
  public void onCreate(SQLiteDatabase d){d.execSQL("CREATE TABLE cases(id INTEGER PRIMARY KEY AUTOINCREMENT, session INTEGER, stamp INTEGER, hero TEXT, phase TEXT, area TEXT, us INTEGER, them INTEGER, swing INTEGER, detail TEXT, outcome INTEGER DEFAULT 0, images BLOB)");}
  public void onUpgrade(SQLiteDatabase d,int a,int b){}
 }
 static Store store;
 static synchronized SQLiteDatabase db(Context c){if(store==null)store=new Store(c.getApplicationContext());return store.getWritableDatabase();}
 static class Snap{
  int t,x,y,a,e;int[] pixels;List<MapAlerts.Mark> friends,foes;
  int count(List<MapAlerts.Mark> list){int n=0;for(MapAlerts.Mark p:list)if(Math.hypot(p.x-x,p.y-y)<60)n++;return n;}
 }
 final ArrayDeque<Snap> history=new ArrayDeque<>();
 int saved=-100,previous=-100;String key="",shortTip="";long session;
 /** 聚焦模式時設為「我」在小地圖的位置，戰例改以我為中心。 */
 MapAlerts.Mark me;
 void clear(){history.clear();previous=-100;shortTip="";}
 static String match(SQLiteDatabase d,long session,String hero,String phase,int a,int e,int swing){
  if(hero.isEmpty()||hero.contains("待確認"))return "英雄待確認。下局開啟記分板，或在戰例中補填英雄。";
  int n=0,loss=0;HashSet<Long> seen=new HashSet<>();
  try(Cursor c=d.rawQuery("SELECT session,outcome,((us-?)*(us-?)+(them-?)*(them-?)+0.25*(swing-?)*(swing-?)) AS dist FROM cases WHERE session!=? AND hero=? AND phase=? AND outcome!=0 ORDER BY dist,id DESC",new String[]{""+a,""+a,""+e,""+e,""+swing,""+swing,""+session,hero,phase})){
   while(c.moveToNext()&&n<5){if(c.getDouble(2)>2.56)break;if(!seen.add(c.getLong(0)))continue;n++;if(c.getInt(1)<0)loss++;}
  }
  return n<3?"其他對局有 "+n+" 筆相似標記，滿 3 局再比較。":"相似的 "+n+" 局中，有利 "+(n-loss)+" 局，失利 "+loss+" 局。這是你標記的戰例結果。";
 }
 void observe(Context c,SharedPreferences p,MapAlerts m,int[] pixels,int t,long now,Review review){
  if(t<0||!p.getBoolean("record",true)){clear();return;}
  if(t<previous-3){clear();session=0;saved=-100;}
  if(t-previous<2)return;
  if(t-previous>6)clear();
  previous=t;
  if(session==0){
   long origin=System.currentTimeMillis()/1000-t,old=p.getLong("origin30",0);
   session=Math.abs(origin-old)<=15?old:origin;p.edit().putLong("origin30",session).apply();
  }
  Snap s=new Snap();s.t=t;s.friends=m.localFriends;s.foes=m.localFoes;
  if(s.friends.size()>5||s.foes.size()>5){shortTip="";return;}
  boolean pit=m.pitSide!=0&&m.pitLeft>0&&m.pitLeft<=60&&(me==null||DragonPlan.near(me,m.pitSide));
  int max=-1;String area="";
  if(pit){s.x=s.y=m.pitSide==1?89:190;area=m.pitSide==1?"上坑":"下坑";}
  else if(me!=null){s.x=me.x;s.y=me.y;area=MapAlerts.ZONES[MapAlerts.zone(me)];}
  else for(MapAlerts.Mark pt:s.foes){
   int x=s.x,y=s.y;s.x=pt.x;s.y=pt.y;int score=s.count(s.friends)+s.count(s.foes);
   if(score>max){max=score;area=MapAlerts.ZONES[MapAlerts.zone(pt)];}else{s.x=x;s.y=y;}
  }
  s.a=s.count(s.friends);s.e=s.count(s.foes);
  if(me!=null)for(MapAlerts.Mark f:s.friends)if(f.distance(me)<=144&&Math.hypot(f.x-s.x,f.y-s.y)<60)s.a--;
  s.a=Math.max(0,s.a);
  if(p.getBoolean("maps30",true))s.pixels=pixels.clone();
  while(!history.isEmpty()&&t-history.peekFirst().t>31)history.removeFirst();
  Snap past=null;for(Snap h:history)if(t-h.t>=6&&t-h.t<=12)past=h;
  history.addLast(s);shortTip="";
  if(area.isEmpty()||s.a+s.e==0||past==null)return;
  int a0=s.count(past.friends),e0=s.count(past.foes),delta=s.e-s.a-e0+a0;
  if(a0+e0==0)return;
  String phase=pit?"龍團":s.a+s.e>=4?"團戰":"對線";
  String reason=s.a==0?"支援未知":s.e==0?"敵方未露面":delta>=2?"支援轉弱":delta<=-2?"友方增援":s.e>s.a?"敵方人多":s.a>s.e?"友方人多":"人數接近";
  if(Math.abs(delta)>=2)shortTip=area+" "+(t-past.t)+"秒｜友"+a0+"→"+s.a+" 敵"+e0+"→"+s.e;
  String k=area+reason+phase;
  if(t-saved<10||(k.equals(key)&&t-saved<30))return;
  saved=t;key=k;
  Field f=m.jungle.field;
  String why=s.a==0||s.e==0?"確認重疊頭像和草叢視野，未露面不等於安全。":delta>=2?"對照哪一側先支援，回看是否仍有退路。":s.a>s.e?"比較追擊與推塔、轉物件的收益，注意未露面的敵人。":s.a<s.e?"比較等支援與換邊清兵，檢查先手後誰能跟上。":"回看第一輪控制及後排距離，對照消耗和直接接戰。";
  if(pit)why+="\n龍坑剩約 "+m.pitLeft+" 秒"+(m.estimated?"（首生估計）":"")+"，核對重擊與中路兵線。";
  if(review.boardAt>=0&&t>=review.boardAt&&t-review.boardAt<=60&&review.gap!=Integer.MIN_VALUE)why+="\n最近團隊經濟差約 "+review.gap+"。";
  String detail=reason+"｜"+(t-past.t)+" 秒內，附近可見友 "+a0+" → "+s.a+"、敵 "+e0+" → "+s.e+"\n"+why;
  for(String line:new String[]{f.route(now),f.lane,review.tip})if(!line.isEmpty())detail+="\n"+line;
  ContentValues v=new ContentValues();v.put("session",session);v.put("stamp",t);v.put("hero",review.hero);v.put("phase",phase);v.put("area",area);v.put("us",s.a);v.put("them",s.e);v.put("swing",Math.max(-2,Math.min(2,delta)));v.put("detail",detail);
  List<Snap> selected=new ArrayList<>();
  if(s.pixels!=null)for(int age:new int[]{30,12,6,0}){
   Snap best=null;for(Snap h:history)if(h.pixels!=null&&Math.abs(t-h.t-age)<=2&&(best==null||Math.abs(t-h.t-age)<Math.abs(t-best.t-age)))best=h;
   if(best!=null&&!selected.contains(best))selected.add(best);
  }
  long reset=p.getLong("cleared",0);
  io.execute(()->{try{
   if(!p.getBoolean("record",true)||reset!=p.getLong("cleared",0))return;
   if(!selected.isEmpty()&&p.getBoolean("maps30",true)){
    ByteArrayOutputStream raw=new ByteArrayOutputStream();DataOutputStream data=new DataOutputStream(raw);
    for(Snap h:selected){
     Bitmap b=Bitmap.createBitmap(h.pixels,278,282,Bitmap.Config.ARGB_8888);ByteArrayOutputStream jpg=new ByteArrayOutputStream();
     b.compress(Bitmap.CompressFormat.JPEG,84,jpg);b.recycle();data.writeInt(h.t);data.writeInt(jpg.size());jpg.writeTo(data);
    }v.put("images",raw.toByteArray());
   }
   SQLiteDatabase d=db(c);d.insertOrThrow("cases",null,v);d.execSQL("DELETE FROM cases WHERE id NOT IN (SELECT id FROM cases ORDER BY id DESC LIMIT 100)");
  }catch(Exception ex){p.edit().putString("coachError","儲存失敗，請確認可用空間").apply();}});
 }
 static void show(Activity h){
  SQLiteDatabase d=db(h);ArrayList<Long> ids=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
  try(Cursor c=d.rawQuery("SELECT id,session,stamp,hero,phase,area,outcome FROM cases ORDER BY id DESC",null)){
   while(c.moveToNext()){ids.add(c.getLong(0));labels.add(android.text.format.DateFormat.format("MM/dd HH:mm",c.getLong(1)*1000)+"　"+MatchHud.time(c.getInt(2))+"　"+c.getString(3)+" "+c.getString(4)+" "+c.getString(5)+(c.getInt(6)==0?"":c.getInt(6)>0?" ✓ 有利":" × 失利"));}
  }
  AlertDialog.Builder b=new AlertDialog.Builder(h).setTitle("個人戰例　"+ids.size()+" / 100").setNegativeButton("關閉",null);
  if(ids.isEmpty())b.setMessage(h.getSharedPreferences("scan",0).getString("coachError","開啟自動擷取、紅點提醒與本機紀錄。對局時鐘穩定後，需同區有前後可比較的標記。"));
  else b.setItems(labels.toArray(new String[0]),(v,i)->detail(h,ids.get(i)));
  b.setNeutralButton("清除戰例",(v,i)->new AlertDialog.Builder(h).setMessage("清除戰例、標記和小地圖？").setNegativeButton("取消",null).setPositiveButton("清除",(r,z)->{h.getSharedPreferences("scan",0).edit().putLong("cleared",System.currentTimeMillis()).apply();io.execute(()->d.delete("cases",null,null));}).show()).show();
 }
 static void detail(Activity h,long id){
  SQLiteDatabase d=db(h);
  try(Cursor c=d.rawQuery("SELECT session,stamp,hero,phase,area,us,them,swing,detail,images,outcome FROM cases WHERE id=?",new String[]{""+id})){
   if(!c.moveToFirst())return;
   ScrollView sv=new ScrollView(h);LinearLayout p=new LinearLayout(h);p.setOrientation(1);p.setPadding(36,12,36,12);sv.addView(p);
   TextView text=new TextView(h);text.setTextSize(16);text.setText(c.getString(8)+"\n\n"+match(d,c.getLong(0),c.getString(2),c.getString(3),c.getInt(5),c.getInt(6),c.getInt(7)));p.addView(text);
   EditText hero=new EditText(h);hero.setSingleLine(true);hero.setHint("補填我方英雄");hero.setText(c.getString(2));p.addView(hero);
   Spinner label=new Spinner(h);label.setAdapter(new ArrayAdapter<String>(h,android.R.layout.simple_spinner_dropdown_item,new String[]{"未標記結果","有利","失利"}));label.setSelection(c.getInt(10)>0?1:c.getInt(10)<0?2:0);p.addView(label);
   if(!c.isNull(9)){
    DataInputStream in=new DataInputStream(new ByteArrayInputStream(c.getBlob(9)));LinearLayout line=null;int i=0;
    while(in.available()>=8){
     if(i++%2==0){line=new LinearLayout(h);p.addView(line);}
     int time=in.readInt(),len=in.readInt();if(len<1||len>in.available())break;
     byte[] bytes=new byte[len];in.readFully(bytes);LinearLayout col=new LinearLayout(h);col.setOrientation(1);line.addView(col,new LinearLayout.LayoutParams(0,-2,1));
     TextView t=new TextView(h);t.setText(MatchHud.time(time));col.addView(t);
     ImageView image=new ImageView(h);image.setAdjustViewBounds(true);image.setImageBitmap(BitmapFactory.decodeByteArray(bytes,0,len));col.addView(image,-1,-2);
    }
   }
   new AlertDialog.Builder(h).setTitle(c.getString(4)+"　"+MatchHud.time(c.getInt(1))).setView(sv).setNegativeButton("返回",(v,i)->show(h)).setPositiveButton("儲存並比較",(v,i)->{
    ContentValues x=new ContentValues();x.put("hero",hero.getText().toString().trim());x.put("outcome",new int[]{0,1,-1}[label.getSelectedItemPosition()]);d.update("cases",x,"id=?",new String[]{""+id});detail(h,id);
   }).show();
  }catch(Exception e){Toast.makeText(h,"戰例讀取失敗",Toast.LENGTH_SHORT).show();}
 }
}
