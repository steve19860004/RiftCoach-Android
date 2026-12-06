package tw.local.riftscan;
import java.util.*;
public class AlarmTest{
 static void check(boolean val){if(!val)throw new AssertionError();}
 @org.junit.Test public void regression(){
 Surprise s=new Surprise();int[] p=new int[278*282];MapAlerts.Mark m=new MapAlerts.Mark(138,139,23);
 check(!s.scan(List.of(),p,1000));check(s.scan(List.of(m),p,3300));check(!s.close&&s.zone==1);
 check(!s.scan(List.of(m),p,5600));check(!s.scan(List.of(),p,6200));check(s.scan(List.of(m),p,7100));
 s=new Surprise();for(int i=0;i<360;i++){double a=i*Math.PI/180;p[(int)Math.round(140+14*Math.sin(a))*278+(int)Math.round(182+14*Math.cos(a))]=0xff23ee41;}
 check(s.scan(List.of(m),p,1000)&&s.close);s.clear();check(!s.scan(List.of(new MapAlerts.Mark(25,25,19)),p,5000));s=new Surprise();int[] blank=new int[p.length];s.scan(List.of(),blank,0);check(s.scan(List.of(m),blank,2000));check(s.scan(List.of(m),p,2800)&&s.close);check(!s.scan(List.of(m),p,6100));System.out.println("11 alarm checks OK");
 }}


