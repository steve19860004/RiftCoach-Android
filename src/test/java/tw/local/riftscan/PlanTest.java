package tw.local.riftscan;
import java.util.*;
public class PlanTest {
 @org.junit.Test public void regression(){
 DragonPlan d=new DragonPlan(); MapAlerts.Mark top=new MapAlerts.Mark(89,90,1),bot=new MapAlerts.Mark(190,191,1);
 int[][] rows={{1,61,2,3,0,-1},{1,60,2,1,0,18},{1,29,2,3,0,19},{1,15,2,2,0,20},{1,9,3,2,0,21},{1,10,3,0,0,22},{1,12,2,1,1,23},{1,-1,2,1,0,-1},{0,10,3,1,0,-1},{2,15,3,2,0,22},{1,0,3,2,0,-1},{1,20,6,1,0,-1}};
 for(int[] r:rows){d.assess(r[0],r[1],true,Collections.nCopies(r[2],top),Collections.nCopies(r[3],top),r[4]>0);if(d.cue!=r[5])throw new AssertionError(d.text);}
 d.assess(2,15,false,List.of(bot,bot,top),List.of(bot,top,top),false);if(d.cue!=21)throw new AssertionError();
 d.said=21; if(d.pending(90000)!=-1)throw new AssertionError();
 System.out.println("14 checks passed");
 }}

