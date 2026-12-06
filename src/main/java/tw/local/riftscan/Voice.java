package tw.local.riftscan;
import android.content.Context;
import android.media.MediaPlayer;
final class Voice {
  static final int[] clips={R.raw.zone0,R.raw.zone1,R.raw.zone2,R.raw.zone3,R.raw.zone4,R.raw.zone5,R.raw.zone6,R.raw.zone7,R.raw.zone8,R.raw.jg0,R.raw.jg1,R.raw.jg2,R.raw.jg3,R.raw.jg4,R.raw.jg5,R.raw.jg6,R.raw.jg7,R.raw.jg8,R.raw.pit0,R.raw.pit1,R.raw.pit2,R.raw.pit3,R.raw.pit4,R.raw.pit5,R.raw.weak,R.raw.wave,R.raw.danger,R.raw.fast0,R.raw.fast1,R.raw.fast2,R.raw.fast3,R.raw.fast4,R.raw.fast5,R.raw.fast6};
  MediaPlayer player;
  long last=-100000;
  long[] next=new long[clips.length];
  void announce(Context c,int i,long now){
    if(i<0||i>=clips.length||now-last<(i>=9&&i<18?3500:6000)||now<next[i])return;
    if(play(c,i)){last=now;next[i]=now+20000;}
  }
  boolean play(Context c,int i){
    stop();
    try{
      player=MediaPlayer.create(c,clips[i]);
      if(player==null)return false;
      player.setOnCompletionListener(p->{if(p==player)stop();});
      player.setOnErrorListener((p,a,b)->{if(p==player)stop();return true;});
      player.start();return true;
    }catch(RuntimeException e){stop();return false;}
  }
  void stop(){if(player!=null){player.release();player=null;}}
}




