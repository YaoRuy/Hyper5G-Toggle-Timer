const fs=require('fs'),assert=require('assert'),vm=require('vm');
const bin=fs.readFileSync('arm64-v8a.so'),dex=fs.readFileSync('classes.dex');
assert.equal(bin.readUInt16LE(18),183);assert(bin.includes(dex));assert(bin.includes('zygisk_module_entry'));assert(dex.includes('Llocal/nr/Cards;'));
let now=1,ctx={Date:{now:()=>now},setInterval(){},toggle:{setAttribute(){}},track:{setAttribute(){},style:{setProperty(){}}},caption:{}};
vm.runInNewContext(fs.readFileSync('module/webroot/index.html','utf8').split('<script>')[1].split('</script>')[0],ctx);
for(let flag of [false,true]){
 if(flag)ctx.toggle.onclick();
 ctx.choose(1);assert.equal(!!ctx.toggle.className,!flag);assert.equal(ctx.caption.textContent,'0:30:00');
 now+=2000;ctx.choose(2);assert.equal(!!ctx.toggle.className,!flag);now+=60001;ctx.draw();assert.equal(!!ctx.toggle.className,flag);
 ctx.choose(1);ctx.choose(0);assert.equal(!!ctx.toggle.className,flag);
}
assert(dex.includes('Llocal/nr/Surface;'));
const shape=fs.readFileSync('module/webroot/index.html','utf8').split('<script>')[2].split('function fit')[0];
vm.runInNewContext(shape,ctx);
for(const w of [205,852]){
 const path=ctx.contour(w,205);
 assert.equal(path.split('C').length-1,8);
 assert(!path.includes('NaN'));
}
// Top-left boundary, measured from origin of the 205px reference button.
const samples=[[1,60],[2,54],[3,48],[4,44],[6,39],[8,34],[10,31],[12,28],[14,25],[19,19]];
for(const [y,x] of samples){
 const t=Math.cbrt(y/19),u=1-t;
 const px=93*u**3+180*u*u*t+114*u*t*t+19*t**3;
 assert(Math.abs(px-x)<2);
}
console.log("Preview, corner samples, arm64 + dex OK");
const src=fs.readFileSync('Panel.java','utf8');
fs.writeFileSync('Check.java',`package local.nr;
import java.util.*;
class Check {
 static class Fake implements Cards.Port{
    boolean on,fail;
    Fake(boolean v){on=v;}
    public boolean read(){return on;}
    public void write(boolean v)throws Exception{if(fail && on!=v)throw new Exception();on=v;}
 }
 static final String TAG=""; ${src.match(/static final int\[\] minutes=.*/)[0]}
 static class AlarmManager{
  static int ELAPSED_REALTIME_WAKEUP=1;
  interface OnAlarmListener{void onAlarm();}
  void setExact(int type,long due,String tag,OnAlarmListener l,Object h){if(fail)throw new RuntimeException();}
  void cancel(OnAlarmListener l){}
 }
 static class KeyguardManager{boolean isDeviceLocked(){return false;}}
 static class App{KeyguardManager getSystemService(Class<?> c){return new KeyguardManager();}}
 static class Row{boolean ready=true;boolean isShown(){return true;}}
 static class Log{static void w(String s,String str,Throwable t){}}
 static Object h;static App app=new App();
 static AlarmManager alarms=new AlarmManager();static AlarmManager.OnAlarmListener alarm;
 static boolean busy,fail,pendingRestore;static long deadline;
 static Map<Integer,Boolean> state,original;
 static void change(Map<Integer,Boolean> a,Map<Integer,Boolean> b,boolean restore){assert a.equals(state);state=b;}
 static void message(String s){}static void refresh(){}static void sync(){}
 ${src.slice(src.indexOf('static void cancel()'),src.indexOf('static void change('))}
 ${src.slice(src.indexOf('static void action('),src.indexOf('static float fraction'))}
 ${src.slice(src.indexOf('static float fraction('),src.indexOf('static class Row'))}
 public static void main(String[] args)throws Exception{
  Sizing design=new Sizing(null);
  assert new Sizing("100,0,21,12,100").effect==0;
  assert new Sizing("100,0,21,12,100,1").effect==1;
  float low=Sizing.unit(902,780,137,3.66f),high=Sizing.unit(1203,1041,183,3.66f);
  assert design.side(low)==153 && design.side(high)==205;
  assert design.padding(902,780,low)==39 && design.padding(1203,1041,high)==52;
  assert new Sizing("999,-99,none,99,1").side(1)==67;
  assert new Sizing("999,-99,none,99,1").bottom==21;
  assert design.side(Sizing.unit(902,0,0,3.66f))==154;
  for(int i=0;i<minutes.length;i++)assert snap(fraction(minutes[i]*60000L))==i;
  assert Cards.mask(12345L,true)==(12345L|Cards.NR);
  assert Cards.mask(12345L|Cards.NR,false)==12345L;
  for(int bits=0;bits<4;bits++){
   Cards cards=new Cards();cards.ports.put(8,new Fake((bits&1)!=0));cards.ports.put(3,new Fake((bits&2)!=0));
   Map<Integer,Boolean> initial=cards.read();state=initial;
   action(new Row(),1,123);assert !state.containsValue(bits!=0) && deadline==1800123;
   cards.apply(initial,state);assert cards.read().equals(state);
   AlarmManager.OnAlarmListener stale=alarm;
   action(new Row(),2,100);assert deadline==3600100;
   stale.onAlarm();assert alarm!=null;
   alarm.onAlarm();assert state.equals(initial) && alarm==null;
   cards.apply(cards.read(),state);assert cards.read().equals(initial);
   action(new Row(),1,0);action(new Row(),0,0);assert state.equals(initial) && alarm==null;
   action(new Row(),1,0);action(new Row(),-1,0);assert state.equals(initial) && alarm==null;
   fail=true;action(new Row(),1,0);assert state.equals(initial) && alarm==null;fail=false;
  }
  Cards c=new Cards();Fake first=new Fake(false),second=new Fake(false);second.fail=true;
  c.ports.put(1,first);c.ports.put(2,second);
  try{c.apply(c.read(),Cards.toggle(c.read()));throw new AssertionError();}catch(Exception expected){}
  assert !first.on && !second.on;
  System.out.println("Dual SIM, rollback, timing and snap tests OK");
 }
}`);
