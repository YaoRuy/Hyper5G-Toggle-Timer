package local.nr;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.provider.Settings;
import android.view.View;
import android.view.WindowManager;
import android.util.Log;
import java.lang.reflect.Method;
import java.util.ArrayList;

// Two cubics per quadrant. Coordinates measured on a 205px volume shortcut.
// The first two control points on each straight edge give zero endpoint curvature.
final class Surface extends Drawable {
    final Path path=new Path();
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    int alpha=255,base;
    boolean glass,liquid;
    final Paint rim=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Matrix movement=new Matrix();
    static boolean os4(){
        String version=android.os.Build.VERSION.INCREMENTAL;
        if(version!=null && version.startsWith("OS4."))return true;
        try{
            String tag=(String)Class.forName("android.os.SystemProperties")
                .getMethod("get",String.class).invoke(null,"ro.mi.os.version.name");
            return "OS4".equals(tag)||tag.startsWith("OS4.");
        }catch(Throwable ignored){return false;}
    }
    static final boolean OS4=os4();
    void liquid(boolean on){
        if(liquid!=on){liquid=on;update();}
    }
    void light(float fraction){
        Shader shader=rim.getShader();
        if(!liquid || shader==null)return;
        movement.setTranslate(getBounds().width()*(fraction-.5f),0);
        shader.setLocalMatrix(movement);invalidateSelf();
    }
    Surface(int color){base=color;}
    void style(int color,boolean advanced){
        if(base==color && glass==advanced)return;
        base=color;glass=advanced;update();
    }
    protected void onBoundsChange(Rect rect){
        float w=rect.width(),h=rect.height(),k=Math.min(w,h)/205f;
        float d=93*k,a=60*k,b=38*k,m=19*k;
        path.rewind();path.moveTo(d,0);path.lineTo(w-d,0);
        path.cubicTo(w-a,0,w-b,0,w-m,m);path.cubicTo(w,b,w,a,w,d);
        path.lineTo(w,h-d);
        path.cubicTo(w,h-a,w,h-b,w-m,h-m);path.cubicTo(w-b,h,w-a,h,w-d,h);
        path.lineTo(d,h);
        path.cubicTo(a,h,b,h,m,h-m);path.cubicTo(0,h-b,0,h-a,0,h-d);
        path.lineTo(0,d);
        path.cubicTo(0,a,0,b,m,m);path.cubicTo(b,0,a,0,d,0);
        path.close();path.offset(rect.left,rect.top);update();
    }
    void update(){
        Rect box=getBounds();
        paint.setShader(null);paint.setColor(base);
        if(liquid && !box.isEmpty()){
            rim.setStyle(Paint.Style.STROKE);
            rim.setStrokeWidth(Math.max(2f,box.height()*.022f));
            rim.setShader(new RadialGradient(box.exactCenterX(),box.top,
                Math.max(box.width()*.65f,box.height()),new int[]{0xeaffffff,0x42f0faff,0x18badcff,0x57ffffff},
                new float[]{0,.38f,.77f,1},Shader.TileMode.CLAMP));
            rim.setAlpha(alpha);
            boolean blue=Color.alpha(base)==255;
            paint.setShader(new LinearGradient(0,box.top,0,box.bottom,
                blue?new int[]{0xff609fff,base,0xff2472ee,0xff428bff}:
                new int[]{0x45ffffff,0x20e9f6ff,0x17bddaff,0x36edfaff},
                new float[]{0,.24f,.74f,1},Shader.TileMode.CLAMP));
            paint.setAlpha(alpha);
        }else if(glass && !box.isEmpty()){
            paint.setShader(new LinearGradient(0,box.top,0,box.bottom,0x24f4f8ff,0x1cf8faff,Shader.TileMode.CLAMP));
            paint.setAlpha(alpha);
        }else paint.setAlpha(Color.alpha(base)*alpha/255);
        invalidateSelf();
    }
    public void draw(Canvas c){
        c.drawPath(path,paint);
        if(liquid && !path.isEmpty()){
            int saved=c.save();c.clipPath(path);c.drawPath(path,rim);c.restoreToCount(saved);
        }
    }
    public void getOutline(Outline o){if(!path.isEmpty()){o.setPath(path);o.setAlpha(0f);}}
    public void setAlpha(int value){alpha=value;update();}
    public int getAlpha(){return alpha;}
    public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}

    static final String KEY="background_blur_enable";
    static int mode(View v,String name){
        try{return (Integer)View.class.getMethod(name).invoke(v);}
        catch(Throwable ignored){return -1;}
    }
    static boolean advanced(View anchor){
        try{
            Context c=anchor.getContext();
            int enabled=Settings.Secure.getInt(c.getContentResolver(),KEY,-1);
            if(enabled==0)return false;
            for(View v=anchor;v!=null;v=v.getParent() instanceof View?(View)v.getParent():null)
                if(mode(v,"getMiViewBlurMode")>0 || mode(v,"getMiBackgroundBlurMode")>0)return true;
            return enabled==1 && c.getSystemService(WindowManager.class).isCrossWindowBlurEnabled();
        }catch(Throwable ignored){return false;}
    }
    // Inherit the native member blend only if the ROM exposes the complete palette.
    // Never change the host window, the SIM views or the settings button.
    static boolean inherit(View anchor,View target,boolean enable,boolean previouslyApplied){
        try{
            if(previouslyApplied){
                View.class.getMethod("setMiViewBlurMode",int.class).invoke(target,0);
                View.class.getMethod("clearMiBackgroundBlendColor").invoke(target);
            }
            if(!enable || mode(anchor,"getMiViewBlurMode")!=3)return false;
            Object raw=View.class.getMethod("getMiBackgroundBlendColors").invoke(anchor);
            if(!(raw instanceof ArrayList) || ((ArrayList<?>)raw).isEmpty())return false;
            ArrayList<Point> palette=new ArrayList<>();
            for(Object item:(ArrayList<?>)raw){
                if(!(item instanceof Point))return false;
                palette.add(new Point((Point)item));
            }
            Method reset=View.class.getMethod("clearMiBackgroundBlendColor");
            Method set=View.class.getMethod("setMiViewBlurMode",int.class);
            Method colors=View.class.getMethod("setMiBackgroundBlendColors",ArrayList.class);
            try{
                set.invoke(target,3);colors.invoke(target,palette);return true;
            }catch(Throwable t){set.invoke(target,0);reset.invoke(target);}
        }catch(Throwable ignored){}
        return false;
    }
}