package asterra;

import com.realtectonics.sim.PlanetData;

/** Each catchment reports its first receiving sea or lake. Longitude is periodic. */
final class Drainage {
    static final int LAKE=1<<22, CLOSED=1<<23;
    final int[] outlets, map;
    private final PlanetData d;
    private final int[] work;
    Drainage(PlanetData data){
        d=data;outlets=new int[d.receiver.length];map=new int[outlets.length];work=new int[outlets.length];
        int seas=0,lakes=0;
        for(int i=0;i<outlets.length;i++){
            int type=water(i);
            if(type!=0 && outlets[i]==0)flood(i,type,type==1?++seas:LAKE|++lakes);
        }
        for(int i=0;i<outlets.length;i++){
            int at=i,count=0;
            while(at>=0 && at<outlets.length && outlets[at]==0){
                work[count++]=at;outlets[at]=-1;at=d.receiver[at];
            }
            int terminal=at>=0 && at<outlets.length && outlets[at]>0?outlets[at]:CLOSED;
            while(count>0)outlets[work[--count]]=terminal;
            map[i]=water(i)==1?0x204d71:water(i)==2?0x40abc2:d.flow[i]>=20?0x68ccdf:0x5e6947;
        }
    }
    private int water(int i){return d.metres[i]<0?1:Float.isFinite(d.lakeMetres[i])?2:0;}
    private int visit(int i,int type,int id,int tail){
        if(outlets[i]==0 && water(i)==type){outlets[i]=id;work[tail++]=i;}return tail;
    }
    private void flood(int start,int type,int id){
        int head=0,tail=visit(start,type,id,0);
        while(head<tail){
            int i=work[head++],x=i%d.w;
            tail=visit(x==0?i+d.w-1:i-1,type,id,tail);
            tail=visit(x==d.w-1?i-d.w+1:i+1,type,id,tail);
            if(i>=d.w)tail=visit(i-d.w,type,id,tail);
            if(i+d.w<outlets.length)tail=visit(i+d.w,type,id,tail);
        }
    }
}
