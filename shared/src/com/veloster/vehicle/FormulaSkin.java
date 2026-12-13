package com.veloster.vehicle;

/** Stable preference keys and button centres measured on the four wheel moulds. */
final class FormulaSkin {
    static final int WHITE=0xfff8fbff,BLACK=0xff060a11;
    static final FormulaSkin[] ALL={
        new FormulaSkin("wheel","N Carbon",0,0,0,0,WHITE,WHITE),
        new FormulaSkin("ferrari","Ferrari",1,0xffffd83b,BLACK,0xffff4353,BLACK,BLACK),
        new FormulaSkin("mercedes","Mercedes",1,0xff36ebce,BLACK,0xff36ebce,BLACK,BLACK),
        new FormulaSkin("mclaren","McLaren",1,0xffff921e,BLACK,0xffff921e,WHITE,BLACK),
        new FormulaSkin("redbullracing","Red Bull Racing",1,0xff293e95,WHITE,0xffffcc31,BLACK,WHITE),
        new FormulaSkin("astonmartin","Aston Martin",2,0xff006756,WHITE,0xffceff3b,BLACK,WHITE),
        new FormulaSkin("alpine","Alpine",2,0xff83cfff,BLACK,0xffff72bf,WHITE,WHITE),
        new FormulaSkin("williams","Williams",2,0xff174ede,WHITE,0xff63c7ff,BLACK,WHITE),
        new FormulaSkin("audi","Audi",2,0xffcfd6df,BLACK,0xffff5026,WHITE,WHITE),
        new FormulaSkin("racingbulls","Racing Bulls",3,0xffebf0ff,BLACK,0xff97a6ff,WHITE,WHITE),
        new FormulaSkin("haasf1team","Haas F1 Team",3,0xffeff1f6,BLACK,0xffff5562,WHITE,BLACK),
        new FormulaSkin("cadillac","Cadillac",3,0xffe8d3ab,BLACK,0xffffdf9d,BLACK,BLACK)
    };
    final String id,name;
    final int panel,ink,accent,topInk,lowerInk,x,yTop,yBottom;
    // Centres on the sloped carbon shoulders, clear of the grip seam and button bezels.
    final int decalX,decalY;
    private final int inset,offset;
    private final float scale;
    FormulaSkin(String id,String name,int body,int panel,int ink,int accent,int topInk,int lowerInk){
        this.id=id;this.name=name;this.panel=panel;this.ink=ink;this.accent=accent;
        this.topInk=topInk;this.lowerInk=lowerInk;
        inset=body==0?0:20;
        offset=body==1||body==2?5:0;
        scale=(800-2*inset)/800f;
        x=body==0?52:body==2?66:62;
        decalX=body==0?73:body==2?84:81;
        decalY=body==0?115:body==2?121:body==1?117:111;
        yTop=body==0?167:body==1?172:body==2?179:166;
        yBottom=body==0?302:body==2?321:310;
    }
    /** Map only the LCD area. Physical controls and shift lights stay on the wheel. */
    void align(android.graphics.Canvas c){
        if(!standard()){c.translate(inset,offset);c.scale(scale,1);}
    }
    int tileAt(float x,float y){return Tiles.hit(Tiles.F1,(x-inset)/scale,y-offset);}
    static FormulaSkin find(String id){
        for(FormulaSkin s:ALL)if(s.id.equals(id))return s;
        return ALL[0];
    }
    boolean standard(){return this==ALL[0];}
    int panel(){return standard()?Theme.current().accent:panel;}
    int ink(){return standard()?Theme.current().onAccent:ink;}
    int accent(){return standard()?Theme.current().accent:accent;}
}
