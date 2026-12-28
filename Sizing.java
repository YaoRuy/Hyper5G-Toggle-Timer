package local.nr;

/** Normalise to the measured footer (284 design units), not physical screen pixels. */
final class Sizing {
    static final String KEY="nr_timer_star_layout";
    final int size, inset, bottom, gap, font, effect;
    Sizing(String value){
        String[] parts=value==null?new String[0]:value.split(",");
        size=read(parts,0,100,80,120);
        inset=read(parts,1,0,-8,12);
        bottom=read(parts,2,21,10,34);
        gap=read(parts,3,12,6,20);
        font=read(parts,4,100,80,120);
        effect=read(parts,5,0,0,2);
    }
    static int read(String[] data,int i,int def,int lo,int hi){
        if(i>=data.length)return def;
        try{return Math.max(lo,Math.min(hi,Integer.parseInt(data[i])));}
        catch(NumberFormatException e){return def;}
    }
    static float unit(int host,int footer,int height,float density){
        if(host<=0)return density;
        float width=footer>host*.72f && footer<host?footer/284f:host/328f;
        if(height>0 && height/50f>width*.88f && height/50f<width*1.12f)
            width=height/50f;
        return Math.max(.5f,Math.min(width,density*1.25f));
    }
    int side(float u){return Math.round(56*u*size/100f);}
    int padding(int host,int footer,float u){
        float edge=footer>host*.72f && footer<host?(host-footer)/2f-8*u:14*u;
        return Math.max(0,Math.round(edge+inset*u));
    }
}
