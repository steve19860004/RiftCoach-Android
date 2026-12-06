package tw.local.riftscan;
public class VoiceTest{
 @org.junit.Test public void cooldownCoversEveryClip(){
  Voice v=new Voice();
  if(v.next.length!=Voice.clips.length)throw new AssertionError("每個語音檔都要有自己的冷卻時間");
  v.announce(null,-1,100000);v.announce(null,Voice.clips.length,100000);
  if(v.last!=-100000)throw new AssertionError("超出範圍的語音編號應該直接略過");
  System.out.println("voice cooldown checks OK");
 }}
