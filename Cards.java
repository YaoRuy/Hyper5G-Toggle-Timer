package local.nr;

import android.content.Context;
import android.telephony.*;
import android.util.Log;
import java.lang.reflect.Method;
import java.util.*;

final class Cards {
    interface Port {
        boolean read() throws Exception;
        void write(boolean on) throws Exception;
    }
    static final String TAG="NrTimer";
    static boolean reported;
    static final long NR=TelephonyManager.NETWORK_TYPE_BITMASK_NR;
    static long mask(long value, boolean on){
        if(value<=0 || (value & ~NR)==0)throw new IllegalStateException("invalid network mask");
        return on ? value|NR : value & ~NR;
    }
    static final class AndroidPort implements Port {
        final TelephonyManager tm;
        AndroidPort(Context c,int id){tm=c.getSystemService(TelephonyManager.class).createForSubscriptionId(id);}
        long get(){
            long value=tm.getAllowedNetworkTypesForReason(TelephonyManager.ALLOWED_NETWORK_TYPES_REASON_USER);
            mask(value,true);
            return value;
        }
        public boolean read(){return (get() & NR)!=0;}
        public void write(boolean on){
            long current=get(), next=mask(current,on);
            if(current!=next)tm.setAllowedNetworkTypesForReason(TelephonyManager.ALLOWED_NETWORK_TYPES_REASON_USER,next);
        }
    }
    static Port vendor(Object service,int slot){
        Class<?> type=service.getClass();
        for(String suffix:new String[]{"ForSlot","ForSlotId","BySlotId","ForPhone","ForPhoneId"}){
            try{
                Method get=type.getMethod("isUserFiveGEnabled"+suffix,int.class);
                Method set;
                try{set=type.getMethod("setUserFiveGEnabled"+suffix,int.class,boolean.class);}
                catch(NoSuchMethodException e){set=type.getMethod("setUserFiveGEnabled"+suffix,boolean.class,int.class);}
                final Method write=set;
                Port p=new Port(){
                    public boolean read() throws Exception{return (Boolean)get.invoke(service,slot);}
                    public void write(boolean v)throws Exception{
                        Object result;
                        if(write.getParameterTypes()[0]==int.class)result=write.invoke(service,slot,v);
                        else result=write.invoke(service,v,slot);
                        if(Boolean.FALSE.equals(result))throw new IllegalStateException("vendor rejected");
                    }
                };
                p.read();return p;
            }catch(Exception ignored){}
        }
        return null;
    }
    static Cards open(Context c)throws Exception{
        List<SubscriptionInfo> list=c.getSystemService(SubscriptionManager.class).getActiveSubscriptionInfoList();
        if(list==null || list.isEmpty())throw new IllegalStateException("No active SIM");
        Object service=null;
        try{
            Class<?> type=Class.forName("miui.telephony.TelephonyManager",true,c.getClassLoader());
            service=type.getMethod("getDefault").invoke(null);
            if(!reported)for(Method method:type.getMethods()){
                if(method.getName().contains("UserFiveGEnabled"))
                    Log.i(TAG,"Available: "+method.getName()+Arrays.toString(method.getParameterTypes()));
            }
        }catch(Exception ignored){}
        Cards cards=new Cards();
        for(SubscriptionInfo sub:list){
            int slot=sub.getSimSlotIndex(), id=sub.getSubscriptionId();
            if(slot<0 || id<0)throw new IllegalStateException("SIM changing");
            Port p=service==null?null:vendor(service,slot);
            if(!reported)Log.i(TAG,"slot "+slot+(p==null?" Android USER":" Xiaomi slot"));
            if(p==null)p=new AndroidPort(c,id);
            cards.ports.put(id,p);
        }
        reported=true;
        return cards;
    }
    final Map<Integer,Port> ports=new TreeMap<>();
    Map<Integer,Boolean> read()throws Exception{
        Map<Integer,Boolean> state=new TreeMap<>();
        for(Map.Entry<Integer,Port> e:ports.entrySet())state.put(e.getKey(),e.getValue().read());
        return state;
    }
    static Map<Integer,Boolean> toggle(Map<Integer,Boolean> before){
        Map<Integer,Boolean> out=new TreeMap<>();
        for(Integer id:before.keySet())out.put(id,!before.containsValue(true));
        return out;
    }
    void apply(Map<Integer,Boolean> from,Map<Integer,Boolean> to)throws Exception{
        if(!ports.keySet().equals(from.keySet()) || !from.keySet().equals(to.keySet()))
            throw new IllegalStateException("SIM set changed");
        List<Integer> attempted=new ArrayList<>();
        try{
            for(Integer id:ports.keySet())if(!from.get(id).equals(to.get(id))){
                attempted.add(id);ports.get(id).write(to.get(id));
            }
            for(int wait:new int[]{100,300,600,1100,1500}){
                Thread.sleep(wait);
                if(read().equals(to))return;
            }
            throw new IllegalStateException("Readback mismatch");
        }catch(Exception e){
            Collections.reverse(attempted);
            for(Integer id:attempted)try{ports.get(id).write(from.get(id));}
            catch(Exception rollback){Log.w(TAG,"rollback failed",rollback);}
            throw e;
        }
    }
}
