package tw.local.riftscan;
import java.util.*;
public class FieldTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 @org.junit.Test public void regression(){
 Field f=new Field();check(f.route(1000).isEmpty());f.sight(82,80,3,1000);f.sight(96,96,3,2300);check(f.route(5300).contains("可能"));check(!f.route(11000).contains("可能"));check(f.route(17000).isEmpty());
 int[] a=new int[278*282];for(int i=0;i<3;i++)for(int y=80;y<84;y++)for(int u=17;u<21;u++)a[(y+i*12)*278+u]=0xffef2525;
 f.wave(a,1000);check(f.lane.isEmpty());f.wave(a,2000);check(!f.lane.isEmpty());Arrays.fill(a,0);f.wave(a,9000);check(f.lane.isEmpty());
 int[] hp=new int[900*409];for(int i=430;i<443;i++)hp[155*900+i]=0xff49ae34;f.hud(hp);check(f.low==1);f.hud(hp);check(f.low==2);Arrays.fill(hp,0);f.hud(hp);check(f.low==0);
 System.out.println("10 field checks passed");
 }}

