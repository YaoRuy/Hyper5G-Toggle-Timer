#include <stdint.h>
typedef unsigned long dev_t, ino_t;
#include "zygisk.hpp"
static unsigned char dex[] = {
#include "dex.inc"
};
class Panel final : public zygisk::ModuleBase {
    JNIEnv *e;
    zygisk::Api *api;
    bool active = false;
public:
    void onLoad(zygisk::Api *a, JNIEnv *env) override { api=a; e=env; }
    void preServerSpecialize(zygisk::ServerSpecializeArgs*) override {
        api->setOption(zygisk::DLCLOSE_MODULE_LIBRARY);
    }
    void preAppSpecialize(zygisk::AppSpecializeArgs *args) override {
        auto name=args->nice_name;
        if(name) {
            const char *p=e->GetStringUTFChars(name,nullptr);
            if(p){
                const char *s="com.android.systemui";
                int i=0;
                while(s[i] && s[i]==p[i]) ++i;
                active=!s[i] && !p[i];
                e->ReleaseStringUTFChars(name,p);
            } else e->ExceptionClear();
        }
        if(!active) api->setOption(zygisk::DLCLOSE_MODULE_LIBRARY);
    }
    void postAppSpecialize(const zygisk::AppSpecializeArgs*) override {
        if(!active) return;
        if(e->PushLocalFrame(32)<0) { e->ExceptionClear(); return; }
        load();
        if(e->ExceptionCheck()) { e->ExceptionDescribe(); e->ExceptionClear(); }
        e->PopLocalFrame(nullptr);
    }
    void load(){
#define CHECK(v,expr) auto v=(expr); if(e->ExceptionCheck() || !v) return
        CHECK(buffer,e->NewDirectByteBuffer(dex,sizeof dex));
        CHECK(cl,e->FindClass("java/lang/ClassLoader"));
        CHECK(get,e->GetStaticMethodID(cl,"getSystemClassLoader","()Ljava/lang/ClassLoader;"));
        CHECK(parent,e->CallStaticObjectMethod(cl,get));
        CHECK(mem,e->FindClass("dalvik/system/InMemoryDexClassLoader"));
        CHECK(init,e->GetMethodID(mem,"<init>","(Ljava/nio/ByteBuffer;Ljava/lang/ClassLoader;)V"));
        CHECK(loader,e->NewObject(mem,init,buffer,parent));
        CHECK(method,e->GetMethodID(cl,"loadClass","(Ljava/lang/String;)Ljava/lang/Class;"));
        CHECK(name,e->NewStringUTF("local.nr.Panel"));
        CHECK(panel,(jclass)e->CallObjectMethod(loader,method,name));
        CHECK(start,e->GetStaticMethodID(panel,"start","()V"));
        e->CallStaticVoidMethod(panel,start);
    }
};
REGISTER_ZYGISK_MODULE(Panel)
