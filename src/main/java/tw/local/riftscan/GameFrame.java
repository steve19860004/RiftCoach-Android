package tw.local.riftscan;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Takes ownership of the input. Caller recycles the returned bitmap. */
final class GameFrame {
    private static final Paint FILTER=new Paint(Paint.FILTER_BITMAP_FLAG);

    private static void layer(Canvas canvas,Bitmap source,ScreenLayout layout,
                              boolean centered,int from,int to){
        float unit=canvas.getHeight()/(float)ScreenLayout.HEIGHT;
        float factor=centered ? (float)(unit/layout.scale) : 1f;
        float left=centered ? (canvas.getWidth()-source.getWidth()*factor)/2f :
                (from==0 ? 0 : layout.rightOffset());
        float top=(float)(-layout.sourceY(0,centered)*factor);
        canvas.save();
        canvas.clipRect(Math.round(from*unit),0,Math.round(to*unit),canvas.getHeight());
        canvas.drawBitmap(source,null,new RectF(left,top,left+source.getWidth()*factor,
                top+source.getHeight()*factor),FILTER);
        canvas.restore();
    }

    static Bitmap normalize(Bitmap source,Names names){
        if(!Names.aspect(source))return source;
        ScreenLayout layout=new ScreenLayout(source.getWidth(),source.getHeight());
        if(layout.nativeLayout())return source;
        // Some devices stretch the entire game instead of anchoring the HUD.
        Bitmap stretched=Bitmap.createScaledBitmap(source,900,409,true);
        boolean original=names.board(stretched)||names.hud(stretched);
        if(stretched!=source)stretched.recycle();
        if(original){
            Bitmap scaled=Bitmap.createScaledBitmap(source,layout.outWidth(),layout.height,true);
            if(scaled!=source)source.recycle();
            return scaled;
        }
        Bitmap probe=Bitmap.createBitmap(900,409,Bitmap.Config.ARGB_8888);
        Canvas check=new Canvas(probe);
        layer(check,source,layout,true,0,900);
        boolean board=names.board(probe);
        probe.recycle();
        Bitmap result=Bitmap.createBitmap(layout.outWidth(),layout.height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(result);
        layer(canvas,source,layout,true,0,900);
        if(!board){
            layer(canvas,source,layout,false,0,310);
            layer(canvas,source,layout,false,600,900);
        }else{
            // The clock remains attached to the screen edge above the overlay.
            canvas.save();
            canvas.clipRect(0,0,result.getWidth(),Math.round(30*result.getHeight()/409f));
            layer(canvas,source,layout,false,650,760);
            canvas.restore();
        }
        source.recycle();
        return result;
    }
}

