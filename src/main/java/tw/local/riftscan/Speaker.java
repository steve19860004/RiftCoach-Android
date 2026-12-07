package tw.local.riftscan;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import java.util.Locale;

/** 聚焦模式的突襲語音：用手機內建的離線中文語音；不可用時改播預錄的「注意附近」。 */
final class Speaker {
    private TextToSpeech tts;
    private boolean ready;

    void start(Context c){
        if(tts!=null)return;
        tts=new TextToSpeech(c.getApplicationContext(),status->{
            if(status!=TextToSpeech.SUCCESS||tts==null)return;
            for(Locale l:new Locale[]{Locale.TAIWAN,Locale.CHINESE,Locale.SIMPLIFIED_CHINESE}){
                int r=tts.setLanguage(l);
                if(r!=TextToSpeech.LANG_MISSING_DATA&&r!=TextToSpeech.LANG_NOT_SUPPORTED){ready=true;return;}
            }
        });
    }

    /** 回傳 true 表示已經播出。 */
    boolean say(Context c,Voice fallback,String text){
        if(ready&&tts!=null&&tts.speak(text,TextToSpeech.QUEUE_FLUSH,null,"focus")==TextToSpeech.SUCCESS){fallback.stop();return true;}
        return fallback.play(c,26);
    }

    void stop(){if(tts!=null)tts.stop();}
    void shutdown(){if(tts!=null){tts.shutdown();tts=null;ready=false;}}
}
