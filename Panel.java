package local.nr;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.view.inspector.WindowInspector;
import android.widget.*;
import java.util.*;

public final class Panel {
    static final String TAG="NrTimer";
    static final int BLUE=0xff347ffa;
    static final int[] minutes={0,30,60,120,480};
    static Handler h;
    static final Set<View> roots=Collections.newSetFromMap(new WeakHashMap<>());
    static final Set<Row> rows=Collections.newSetFromMap(new WeakHashMap<>());
    static final Runnable scan=Panel::inspect;
    static Context app;

    static AlarmManager alarms;
    static AlarmManager.OnAlarmListener alarm;

    static long deadline;

    static boolean warned;

    public static void start(){
        new Thread(()->{
            try{
                for(int i=0;i<120 && Looper.getMainLooper()==null;i++) Thread.sleep(250);
                if(Looper.getMainLooper()==null)return;
                h=new Handler(Looper.getMainLooper());
                for(int sec:new int[]{2,6,15,40,90}) h.postDelayed(Panel::inspect,sec*1000L);
                Log.i(TAG,"SystemUI ready");
            }catch(Throwable t){Log.w(TAG,"init",t);}
        },"NrTimer-init").start();
    }
    static void later(){
        if(!h.hasCallbacks(scan)) h.postDelayed(scan,80);
    }
    static void inspect(){
        try {
            for(Row r:rows)r.seen=false;
            for(View root:WindowInspector.getGlobalWindowViews()){
                if(root.getHandler()==null || root.getHandler().getLooper()!=h.getLooper())continue;
                if(roots.add(root)){
                    ViewTreeObserver tree=root.getViewTreeObserver();
                    tree.addOnGlobalLayoutListener(Panel::later);
                    tree.addOnWindowFocusChangeListener(f->later());
                    if(app==null && root.getContext().getApplicationContext()!=null){
                        app=root.getContext().getApplicationContext();
                        alarms=app.getSystemService(AlarmManager.class);
                        app.registerReceiver(new BroadcastReceiver(){
                            public void onReceive(Context c, Intent i){later();}
                        },new IntentFilter(Intent.ACTION_SCREEN_ON),Context.RECEIVER_NOT_EXPORTED);
                    }
                }
                if(app==null || !root.isShown() || root.getWindowVisibility()!=View.VISIBLE
                        || root.getHeight()<240*root.getResources().getDisplayMetrics().density)continue;
                ArrayList<View> links=new ArrayList<>();
                root.findViewsWithText(links,"更多设置",View.FIND_VIEWS_WITH_TEXT);
                if(links.isEmpty()){
                    root.findViewsWithText(links,"更多设置",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
                    root.findViewsWithText(links,"More settings",View.FIND_VIEWS_WITH_TEXT|View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
                }
                for(View v:links)if(v.isShown() && label(v,"更多设置","More settings")) mount(v);
            }
            for(Row r:rows)if(!r.seen && r.getVisibility()!=View.GONE){
                r.setVisibility(View.GONE);
                r.removeCallbacks(r.tick);
            }
        }catch(Throwable t){if(!warned){warned=true;Log.w(TAG,"layout",t);}}
    }
    static boolean label(View v,String zh,String en){
        CharSequence text=v instanceof TextView?((TextView)v).getText():null;
        CharSequence desc=v.getContentDescription();
        return (text!=null && (zh.contentEquals(text)||en.equalsIgnoreCase(text.toString())))
            || (desc!=null && (zh.contentEquals(desc)||en.equalsIgnoreCase(desc.toString())));
    }
    static boolean cellular(View v,int depth){
        if(depth>12 || v.getVisibility()!=View.VISIBLE)return false;
        if(label(v,"移动数据","Mobile data"))return true;
        if(v.getClass().getName().endsWith(".QSDetailContent")){
            try{
                java.lang.reflect.Field field=v.getClass().getDeclaredField("suffix");
                field.setAccessible(true);
                if("Cellular".equals(field.get(v)))return true;
            }catch(Exception ignored){}
        }
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++)if(cellular(g.getChildAt(i),depth+1))return true;
        }
        return false;
    }
    static void mount(View link)throws Exception{
        LinearLayout host=null;
        View before=null;
        boolean found=false;
        View child=link;
        for(int i=0;i<8 && child.getParent() instanceof ViewGroup;i++){
            ViewGroup p=(ViewGroup)child.getParent();
            if(p==link.getRootView())break;
            if(p instanceof LinearLayout && ((LinearLayout)p).getOrientation()==LinearLayout.VERTICAL
                    && p.getChildCount()>=2 && !(p instanceof RadioGroup)){
                host=(LinearLayout)p;before=child;
            }
            if(cellular(p,0)){found=true;if(host!=null)break;}
            child=p;
        }
        if(!found || host==null)return;
        int at=host.indexOfChild(before);
        if(at<1)return;
        if(host.getChildAt(at-1) instanceof Row){
            Row row=(Row)host.getChildAt(at-1);
            row.link=link;row.seen=true;
            if(row.getVisibility()!=View.VISIBLE)row.setVisibility(View.VISIBLE);
            if(!row.active)row.refresh();
            return;
        }
        Row row=new Row(host.getContext(),link);
        row.seen=true;
        rows.add(row);
        LinearLayout.LayoutParams space=new LinearLayout.LayoutParams(-1,-2);
        space.topMargin=-row.dp(13);
        host.addView(row,at,space);
        row.refresh();
        Log.i(TAG,"v0.3.1 row attached");
    }
    static final java.util.concurrent.ExecutorService worker=
        java.util.concurrent.Executors.newSingleThreadExecutor(r->new Thread(r,"NrTimer-cards"));
    static Map<Integer,Boolean> state,original;
    static boolean busy,reading,pendingRestore;
    static long revision;
    static void message(String text){
        try{Toast.makeText(app,text,Toast.LENGTH_SHORT).show();}catch(Throwable ignored){}
    }
    static void refresh(){for(Row r:rows)if(r.isShown())r.paintState();}
    static void sync(){
        if(busy || reading)return;
        reading=true;
        long rev=revision;
        worker.execute(()->{
            try{
                Map<Integer,Boolean> now=Cards.open(app).read();
                h.post(()->{
                    reading=false;
                    if(rev!=revision)return;
                    state=now;
                    if(original!=null && !now.equals(Cards.toggle(original))){
                        cancel();
                        message("SIM 或 5G 设置已改变，已取消定时");
                    }
                    refresh();
                });
            }catch(Throwable t){
                Log.w(TAG,"SIM read",t);
                h.post(()->{reading=false;if(revision==rev){state=null;refresh();}});
            }
        });
    }
    static void cancel(){
        AlarmManager.OnAlarmListener old=alarm;
        alarm=null;deadline=0;original=null;pendingRestore=false;
        if(old!=null)try{alarms.cancel(old);}catch(Throwable t){Log.w(TAG,"cancel",t);}
    }
    static void schedule(long due){
        AlarmManager.OnAlarmListener next=new AlarmManager.OnAlarmListener(){
            public void onAlarm(){if(alarm==this)finishTimer();}
        };
        alarms.setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP,due,TAG,next,h);
        AlarmManager.OnAlarmListener old=alarm;
        alarm=next;deadline=due;
        if(old!=null)try{alarms.cancel(old);}catch(Throwable t){Log.w(TAG,"replace",t);}
    }
    static void finishTimer(){
        if(original==null)return;
        if(busy){pendingRestore=true;return;}
        Map<Integer,Boolean> target=original;
        cancel();
        change(Cards.toggle(target),target,true);
    }
    static void change(Map<Integer,Boolean> from,Map<Integer,Boolean> target,boolean restoring){
        busy=true;revision++;state=target;refresh();
        worker.execute(()->{
            try{
                Cards cards=Cards.open(app);
                Map<Integer,Boolean> live=cards.read();
                if(!live.equals(from))throw new IllegalStateException("SIM or preference changed");
                cards.apply(live,target);
                Log.i(TAG,"Verified "+target.size()+" SIM preferences");
                h.post(()->{busy=false;refresh();if(pendingRestore)finishTimer();});
            }catch(Throwable t){
                Log.w(TAG,"SIM write/verify",t);
                h.post(()->{
                    busy=false;cancel();state=from;refresh();sync();
                    message(restoring?"5G 恢复未确认，请检查两张卡":"未能统一切换，请检查两张卡的 5G 设置");
                });
            }
        });
    }
    static void action(Row row,int index,long released){
        if(busy || !row.isShown() || !row.ready)return;
        try{
            if(app.getSystemService(KeyguardManager.class).isDeviceLocked()){
                message("请解锁后操作");return;
            }
            if(index==0 || (index<0 && original!=null)){finishTimer();return;}
            if(state==null){sync();message("无法读取 5G 偏好，请查看 NrTimer 日志");return;}
            if(index>0){
                schedule(released+minutes[index]*60000L);
                if(original!=null){refresh();return;}
                original=state;
            }
            change(state,Cards.toggle(state),false);
        }catch(Throwable t){Log.w(TAG,"action",t);message("无法设置 5G 定时");}
        finally{refresh();}
    }
    static float fraction(long remaining){
        if(remaining<=0)return 0;
        for(int i=1;i<minutes.length;i++){
            long low=minutes[i-1]*60000L,high=minutes[i]*60000L;
            if(remaining<=high)return (i-1+(remaining-low)/(float)(high-low))/(minutes.length-1);
        }
        return 1;
    }
    static int snap(float progress){
        return Math.max(0,Math.min(minutes.length-1,Math.round(progress*(minutes.length-1))));
    }
    static class Row extends LinearLayout {
        final TextView button;
        final Slider bar;
        View link;
        boolean active,seen,ready;
        int stable,previous=Integer.MIN_VALUE;
        final Surface keyFace=new Surface(0x2bffffff),trackFace=new Surface(0x2bffffff);
        boolean glass,nativeButton,nativeTrack,observing;
        final android.database.ContentObserver material=new android.database.ContentObserver(h){
            public void onChange(boolean self){if(isAttachedToWindow())applyMaterial();}
        };
        void applyMaterial(){
            glass=Surface.advanced(link);
            boolean liquid=sizing.effect==1 || (sizing.effect==0 && Surface.OS4 && glass);
            trackFace.liquid(liquid);keyFace.liquid(liquid);
            nativeTrack=Surface.inherit(link,bar,glass,nativeTrack);
            nativeButton=Surface.inherit(link,button,glass && shownColor!=BLUE,nativeButton);
            trackFace.style(nativeTrack?0x12ffffff:0x2bffffff,glass && !nativeTrack);
            keyFace.style(shownColor==BLUE?BLUE:nativeButton?0x12ffffff:0x2bffffff,glass && !nativeButton && shownColor!=BLUE);
            bar.invalidate();
        }
        final Rect r=new Rect(),s=new Rect();
        float unit;
        Sizing sizing=new Sizing(null);
        int dp(int n){return Math.round(n*(unit>0?unit:getResources().getDisplayMetrics().density));}
        final android.database.ContentObserver prefs=new android.database.ContentObserver(h){
            public void onChange(boolean self){if(isAttachedToWindow())readPrefs();}
        };
        void readPrefs(){
            try{sizing=new Sizing(android.provider.Settings.Secure.getString(getContext().getContentResolver(),Sizing.KEY));}
            catch(Throwable ignored){sizing=new Sizing(null);}
            if(active && link!=null && bar!=null)applyMaterial();
            requestLayout();
        }
        void setMargin(){
            if(!(getLayoutParams() instanceof LinearLayout.LayoutParams))return;
            LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)getLayoutParams();
            if(lp.topMargin!=-dp(13)){lp.topMargin=-dp(13);requestLayout();}
        }
        Row(Context c,View anchor){
            super(c);link=anchor;
            unit=Sizing.unit(anchor.getRootView().getWidth(),link.getWidth(),link.getHeight(),getResources().getDisplayMetrics().density);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(14),0,dp(14),dp(21));
            button=new TextView(c);
            button.setBackground(keyFace);
            button.setText("5G");button.setTextSize(19);button.setIncludeFontPadding(false);
            button.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            button.setGravity(Gravity.CENTER);button.setTextColor(Color.WHITE);
            button.setOnClickListener(v->action(this,-1,SystemClock.elapsedRealtime()));
            button.setOnTouchListener((v,e)->{
                boolean press=e.getActionMasked()==MotionEvent.ACTION_DOWN;
                keyFace.light(press?e.getX()/Math.max(1,v.getWidth()):.5f);
                if(press && ready && !busy)v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if(press || e.getActionMasked()==MotionEvent.ACTION_UP || e.getActionMasked()==MotionEvent.ACTION_CANCEL){
                    v.animate().cancel();
                    if(press)v.animate().scaleX(.93f).scaleY(.93f).setDuration(75)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
                    else v.animate().scaleX(1).scaleY(1).setDuration(220)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.1f)).start();
                }
                return false;
            });
            addView(button,new LayoutParams(dp(56),dp(56)));
            bar=new Slider(c,this);
            LayoutParams lp=new LayoutParams(0,dp(56),1);lp.leftMargin=dp(12);addView(bar,lp);
            setAlpha(0);
        }
        protected void onMeasure(int widthSpec,int heightSpec){
            int w=MeasureSpec.getSize(widthSpec),footer=link.getWidth();
            unit=Sizing.unit(w,footer,link.getHeight(),getResources().getDisplayMetrics().density);
            int inset=sizing.padding(w,footer,unit),side=sizing.side(unit);
            if(getPaddingLeft()!=inset || getPaddingBottom()!=dp(sizing.bottom))
                setPadding(inset,0,inset,dp(sizing.bottom));
            button.getLayoutParams().width=button.getLayoutParams().height=side;
            bar.getLayoutParams().height=side;
            ((LayoutParams)bar.getLayoutParams()).leftMargin=dp(sizing.gap);
            float textScale=Math.min(1.15f,getResources().getConfiguration().fontScale)*sizing.font/100f;
            button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,side*19/56f*textScale);
            bar.p.setTextSize(Math.min(side*14/56f*textScale,Math.max(1,w-2*inset-side-dp(sizing.gap))/6f));
            if(getLayoutParams() instanceof LayoutParams && ((LayoutParams)getLayoutParams()).topMargin!=-dp(13))post(this::setMargin);
            super.onMeasure(widthSpec,heightSpec);
        }
        final ViewTreeObserver.OnPreDrawListener guard=()->{
            try{
                if(!isShown() || getWindowVisibility()!=VISIBLE || !link.isShown() ||
                   !getGlobalVisibleRect(r) || !link.getGlobalVisibleRect(s) ||
                   r.bottom>s.top+dp(1) || r.height()<dp(50)){
                    hideRow();
                }else if(!ready){
                    int gap=s.top-r.bottom;
                    stable=Math.abs(gap-previous)<=1?stable+1:0;
                    previous=gap;
                    if(stable>=2){
                        ready=true;setScaleX(.985f);setScaleY(.985f);
                        animate().scaleX(1).scaleY(1).alpha(1).setDuration(155)
                            .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();paintState();
                    }else postInvalidateOnAnimation();
                }
            }catch(Throwable t){hideRow();}
            return true;
        };
        void hideRow(){
            if(ready || getAlpha()!=0){animate().cancel();setAlpha(0);setScaleX(1);setScaleY(1);}
            ready=false;stable=0;previous=Integer.MIN_VALUE;removeCallbacks(tick);
            if(bar!=null)bar.stopDrag();
        }
        final Runnable tick=()->{if(ready && isShown() && alarm!=null)paintState();};
        protected void onAttachedToWindow(){
            super.onAttachedToWindow();readPrefs();
            try{getContext().getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(Sizing.KEY),false,prefs);}catch(Throwable ignored){}
            getViewTreeObserver().addOnPreDrawListener(guard);
            try{
                getContext().getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(Surface.KEY),false,material);
                observing=true;
            }catch(Throwable ignored){}
            post(this::refresh);
        }
        protected void onVisibilityChanged(View v,int visibility){
            super.onVisibilityChanged(v,visibility);
            if(bar!=null){active=false;hideRow();if(visibility==VISIBLE)post(this::refresh);}
        }
        protected void onDetachedFromWindow(){
            try{getContext().getContentResolver().unregisterContentObserver(prefs);}catch(Throwable ignored){}
            if(observing)try{getContext().getContentResolver().unregisterContentObserver(material);}catch(Throwable ignored){}
            observing=false;
            if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnPreDrawListener(guard);
            hideRow();active=false;super.onDetachedFromWindow();
        }
        void refresh(){
            if(!isShown()){active=false;return;}
            if(!active){active=true;applyMaterial();sync();}
            paintState();
        }
        int shownColor;
        void paintState(){
            removeCallbacks(tick);
            boolean on=state!=null && state.containsValue(true);
            int color=on?BLUE:0x2bffffff;
            if(color!=shownColor){
                shownColor=color;
                if(glass)nativeButton=Surface.inherit(link,button,!on,nativeButton);
                keyFace.style(nativeButton?0x12ffffff:color,glass && !on && !nativeButton);
                button.setContentDescription(on?"关闭 5G":"开启 5G");
            }
            bar.invalidate();
            long left=deadline-SystemClock.elapsedRealtime();
            if(ready && alarm!=null && left>0 && isShown())postDelayed(tick,Math.max(40,left%1000+15));
        }
    }
    static final class Bubble extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path tail=new Path();
        String label="";
        float pointer;
        Bubble(Context c){super(c);}
        protected void onDraw(Canvas c){
            float d=getHeight()/32f;
            float bottom=getHeight()-5*d;
            p.setColor(0xff2b2b2e);c.drawRoundRect(0,0,getWidth(),bottom,10*d,10*d,p);
            tail.reset();tail.moveTo(pointer-5*d,bottom-1);tail.lineTo(pointer,getHeight());
            tail.lineTo(pointer+5*d,bottom-1);tail.close();c.drawPath(tail,p);
            p.setTextAlign(Paint.Align.CENTER);p.setColor(0xffeeeeee);p.setTextSize(12*d);
            c.drawText(label,getWidth()/2f,(bottom-p.ascent()-p.descent())/2,p);
        }
    }
    static class Slider extends View {
        final Row row;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Bubble bubble;
        ViewGroup overlay;
        boolean dragging,held;
        float down,fill;
        int index;
        final int[] a=new int[2],b=new int[2];
        Slider(Context c,Row r){
            super(c);row=r;setBackground(r.trackFace);
            setClipToOutline(true);setContentDescription("滑动定时");
            p.setTextAlign(Paint.Align.CENTER);p.setTextSize(r.dp(14));
        }
        void tip(){
            if(!(getRootView() instanceof ViewGroup))return;
            if(bubble==null){
                overlay=(ViewGroup)getRootView();
                bubble=new Bubble(getContext());
                overlay.getOverlay().add(bubble);
            }
            getLocationOnScreen(a);overlay.getLocationOnScreen(b);
            int m=minutes[index],w=row.dp(m==30?57:50),height=row.dp(32);
            bubble.label=m==0?(alarm==null?"取消":"恢复"):m==30?"30分钟":m/60+"小时";
            int x=a[0]-b[0]+Math.round(getWidth()*index/(float)(minutes.length-1));
            int left=Math.max(row.dp(5),Math.min(overlay.getWidth()-w-row.dp(5),x-w/2));
            int top=a[1]-b[1]-height-row.dp(5);
            bubble.pointer=Math.max(row.dp(9),Math.min(w-row.dp(9),x-left));
            bubble.layout(left,top,left+w,top+height);bubble.invalidate();
        }
        void stopDrag(){
            row.trackFace.light(.5f);
            if(bubble!=null){overlay.getOverlay().remove(bubble);bubble=null;overlay=null;}
            if(held || dragging){
                held=dragging=false;
                if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
                invalidate();
            }
        }
        protected void onDetachedFromWindow(){stopDrag();super.onDetachedFromWindow();}
        protected void onDraw(Canvas c){
            int w=getWidth(),h=getHeight();
            long left=Math.max(0,deadline-SystemClock.elapsedRealtime());
            float edge=w*(dragging?fill:fraction(left));
            p.setColor(row.glass?0xf2f4faff:0xfaf9fbff);c.drawRect(0,0,edge,h,p);
            if(dragging){
                p.setColor(0x65ffffff);
                for(int i=1;i<minutes.length-1;i++){
                    float x=w*i/(float)(minutes.length-1);
                    if(x>edge+2)c.drawRoundRect(x-row.dp(1),h/2f-row.dp(4),x+row.dp(1),h/2f+row.dp(4),3,3,p);
                }
                return;
            }
            long t=(left+999)/1000;
            String text=alarm==null?"滑动定时":String.format(Locale.ROOT,"%d:%02d:%02d",t/3600,t/60%60,t%60);
            float y=(h-p.ascent()-p.descent())/2;
            p.setColor(Color.WHITE);c.drawText(text,w/2f,y,p);
            if(edge>0){
                c.save();c.clipRect(0,0,edge,h);p.setColor(BLUE);c.drawText(text,w/2f,y,p);c.restore();
            }
        }
        void preview(float x){
            fill=Math.min(1,Math.max(0,x/Math.max(1,getWidth())));
            row.trackFace.light(fill);
            int next=snap(fill);
            if(next!=index)performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            index=next;tip();invalidate();
        }
        public boolean onTouchEvent(MotionEvent e){
            try{
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:
                        if(busy || !row.ready)return false;
                        down=e.getX();held=true;getParent().requestDisallowInterceptTouchEvent(true);break;
                    case MotionEvent.ACTION_MOVE:
                        if(held && (dragging || Math.abs(e.getX()-down)>ViewConfiguration.get(getContext()).getScaledTouchSlop())){
                            dragging=true;preview(e.getX());
                        }break;
                    case MotionEvent.ACTION_UP:
                        long released=SystemClock.elapsedRealtime();
                        boolean commit=held && (dragging || Math.abs(e.getX()-down)>ViewConfiguration.get(getContext()).getScaledTouchSlop());
                        int choice=snap(e.getX()/Math.max(1,getWidth()));
                        stopDrag();if(commit)action(row,choice,released);break;
                    case MotionEvent.ACTION_POINTER_DOWN:
                    case MotionEvent.ACTION_CANCEL:stopDrag();break;
                }
            }catch(Throwable t){stopDrag();Log.w(TAG,"gesture",t);}
            return true;
        }
    }
}
