package com.crystal.guideline;

import android.media.Image;
import android.graphics.Rect;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class BallDetector {
    public static final class Ball {
        public final float x, y, radius;
        public final boolean cue;
        Ball(float x, float y, float radius, boolean cue) {
            this.x=x; this.y=y; this.radius=radius; this.cue=cue;
        }
    }
    private BallDetector() {}

    public static List<Ball> detect(Image image) {
        List<Ball> result = new ArrayList<>();
        if (image == null || image.getPlanes().length == 0) return result;
        int w=image.getWidth(), h=image.getHeight();
        Image.Plane plane=image.getPlanes()[0];
        ByteBuffer b=plane.getBuffer();
        int ps=plane.getPixelStride(), rs=plane.getRowStride();
        int step=3, gw=(w+step-1)/step, gh=(h+step-1)/step;
        byte[] mask=new byte[gw*gh];
        for(int gy=0; gy<gh; gy++) {
            int y=Math.min(h-1,gy*step);
            for(int gx=0; gx<gw; gx++) {
                int x=Math.min(w-1,gx*step);
                int i=y*rs+x*ps;
                int r=b.get(i)&255, g=b.get(i+1)&255, bl=b.get(i+2)&255;
                boolean white=r>178 && g>178 && bl>178 &&
                        Math.max(r,Math.max(g,bl))-Math.min(r,Math.min(g,bl))<38;
                int max=Math.max(r,Math.max(g,bl)), min=Math.min(r,Math.min(g,bl));
                boolean vivid=max>105 && max-min>58 && !(g>r*1.12f && g>bl*1.08f);
                mask[gy*gw+gx]=(byte)(white?1:(vivid?2:0));
            }
        }
        boolean[] seen=new boolean[mask.length];
        int[] queue=new int[mask.length];
        for(int p=0;p<mask.length;p++) {
            if(mask[p]==0 || seen[p]) continue;
            byte type=mask[p]; int head=0,tail=0;
            queue[tail++]=p; seen[p]=true;
            int minX=gw,maxX=0,minY=gh,maxY=0,count=0,sumX=0,sumY=0;
            while(head<tail) {
                int q=queue[head++], x=q%gw, y=q/gw;
                count++; sumX+=x; sumY+=y;
                minX=Math.min(minX,x); maxX=Math.max(maxX,x);
                minY=Math.min(minY,y); maxY=Math.max(maxY,y);
                for(int dy=-1;dy<=1;dy++) for(int dx=-1;dx<=1;dx++) {
                    if(dx==0&&dy==0) continue;
                    int nx=x+dx,ny=y+dy;
                    if(nx<0||ny<0||nx>=gw||ny>=gh) continue;
                    int ni=ny*gw+nx;
                    if(!seen[ni]&&mask[ni]==type) { seen[ni]=true; queue[tail++]=ni; }
                }
            }
            int bw=maxX-minX+1,bh=maxY-minY+1;
            if(count<7 || bw<3 || bh<3 || bw>55 || bh>55) continue;
            float ratio=(float)bw/(float)bh;
            if(ratio<0.55f||ratio>1.8f) continue;
            float cx=(sumX/(float)count)*step, cy=(sumY/(float)count)*step;
            float radius=((bw+bh)*step)/4f;
            result.add(new Ball(cx,cy,radius,type==1));
        }
        return result;
    }
}