package com.crystal.guideline;

import android.media.Image;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public final class BallDetector {
    private static volatile String debugStatus = "Waiting for screen frames";
    public static String getDebugStatus() { return debugStatus; }
    public static final class Ball {
        public final float x, y, radius;
        public final boolean cue;
        Ball(float x, float y, float radius, boolean cue) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.cue = cue;
        }
    }

    private static final class Candidate {
        float x, y, radius;
        int type, pixels;
        Candidate(float x, float y, float radius, int type, int pixels) {
            this.x=x; this.y=y; this.radius=radius; this.type=type; this.pixels=pixels;
        }
    }

    private BallDetector() {}
    private static boolean hasRedRailFrame(ByteBuffer buffer, int width, int height,
            int rowStride, int pixelStride, int left, int top, int right, int bottom, int step) {
        int shortSide = Math.min(right - left + 1, bottom - top + 1);
        int offset = Math.max(4, Math.round(shortSide * 0.060f));
        int radius = Math.max(2, Math.round(shortSide * 0.030f));
        int[][] centers = {
                {(left + right) / 2, top - offset},
                {(left + right) / 2, bottom + offset},
                {left - offset, (top + bottom) / 2},
                {right + offset, (top + bottom) / 2}
        };
        int matchingSides = 0;
        for (int[] center : centers) {
            int samples = 0, red = 0;
            for (int dy = -radius; dy <= radius; dy += 2) {
                for (int dx = -radius; dx <= radius; dx += 2) {
                    int gx = center[0] + dx, gy = center[1] + dy;
                    int x = gx * step, y = gy * step;
                    if (gx < 0 || gy < 0 || x >= width || y >= height) continue;
                    int index = y * rowStride + x * pixelStride;
                    int r = buffer.get(index) & 255;
                    int g = buffer.get(index + 1) & 255;
                    int b = buffer.get(index + 2) & 255;
                    samples++;
                    if (r > 82 && r > g * 1.22f && r > b * 1.18f) red++;
                }
            }
            if (samples > 0 && red / (float) samples >= 0.16f) matchingSides++;
        }
        return matchingSides >= 3;
    }


    public static List<Ball> detect(Image image) {
        List<Ball> result = new ArrayList<>();
        if (image == null || image.getPlanes().length == 0) { debugStatus = "No image frame"; return result; }

        int width=image.getWidth(), height=image.getHeight();
        Image.Plane plane=image.getPlanes()[0];
        ByteBuffer buffer=plane.getBuffer();
        int pixelStride=plane.getPixelStride(), rowStride=plane.getRowStride();
        final int step=3;
        int gw=(width+step-1)/step, gh=(height+step-1)/step;
        byte[] felt=new byte[gw*gh];

        // Locate the largest connected green, blue, or cyan felt region.
        for (int gy=0; gy<gh; gy++) {
            int y=Math.min(height-1,gy*step);
            for (int gx=0; gx<gw; gx++) {
                int x=Math.min(width-1,gx*step);
                int i=y*rowStride+x*pixelStride;
                int r=buffer.get(i)&255, g=buffer.get(i+1)&255, b=buffer.get(i+2)&255;
                boolean blueFelt = b>78 && b-r>24 && b>r*1.16f && g>r*1.04f;
                boolean greenFelt = g>62 && g-r>18 && g>b*1.02f && g>r*1.12f;
                if (blueFelt || greenFelt) {
                    felt[gy*gw+gx]=1;
                }
            }
        }

        boolean[] seen=new boolean[felt.length];
        int[] queue=new int[felt.length];
        int bestCount=0, left=0, top=0, right=0, bottom=0;
        for (int p=0; p<felt.length; p++) {
            if (felt[p]==0 || seen[p]) continue;
            int head=0, tail=0, minX=gw, minY=gh, maxX=0, maxY=0;
            queue[tail++]=p; seen[p]=true;
            while (head<tail) {
                int q=queue[head++], x=q%gw, y=q/gw;
                minX=Math.min(minX,x); maxX=Math.max(maxX,x);
                minY=Math.min(minY,y); maxY=Math.max(maxY,y);
                for (int dy=-1; dy<=1; dy++) for (int dx=-1; dx<=1; dx++) {
                    if (dx==0 && dy==0) continue;
                    int nx=x+dx, ny=y+dy;
                    if (nx<0 || ny<0 || nx>=gw || ny>=gh) continue;
                    int ni=ny*gw+nx;
                    if (!seen[ni] && felt[ni]!=0) {
                        seen[ni]=true; queue[tail++]=ni;
                    }
                }
            }
            if (tail>bestCount) {
                bestCount=tail; left=minX; right=maxX; top=minY; bottom=maxY;
            }
        }

        int tableW=right-left+1, tableH=bottom-top+1;
        if (bestCount<100 || tableW<gw*0.38f || tableH<gh*0.30f) { debugStatus = "Table not found | felt=" + bestCount + " | frame=" + width + "x" + height; return result; }
        float tableRatio=(float)tableW/tableH;
        float fill=bestCount/(float)(tableW*tableH);
        // A phone screenshot is portrait: the pool table may be shown either
        // landscape (ratio > 1) or rotated/portrait (ratio < 1).
        // Validate the long-to-short side ratio instead of assuming landscape.
        float longShortRatio = Math.max(tableRatio, 1.0f / Math.max(0.01f, tableRatio));
        if (longShortRatio < 1.25f || longShortRatio > 2.65f || fill < 0.30f) {
            debugStatus = "Table rejected | ratio=" + String.format(java.util.Locale.US, "%.2f", tableRatio)
                    + " | fill=" + String.format(java.util.Locale.US, "%.2f", fill);
            return result;
        }

        // A blue/teal wallpaper can look like felt. Require the colored cushion
        // frame around the candidate before accepting it as a pool table.
        if (!hasRedRailFrame(buffer, width, height, rowStride, pixelStride,
                left, top, right, bottom, step)) {
            debugStatus = "Table not found | cushion frame missing";
            return result;
        }

        // Only inspect pixels inside the detected felt rectangle.
        byte[] mask=new byte[felt.length];
        for (int gy=top+2; gy<bottom-1; gy++) {
            int y=Math.min(height-1,gy*step);
            for (int gx=left+2; gx<right-1; gx++) {
                int x=Math.min(width-1,gx*step);
                int i=y*rowStride+x*pixelStride;
                int r=buffer.get(i)&255, g=buffer.get(i+1)&255, b=buffer.get(i+2)&255;
                int max=Math.max(r,Math.max(g,b)), min=Math.min(r,Math.min(g,b));
                int type=0;
                boolean white=min>178 && max-min<58;
                boolean blueFelt=b>r*1.12f && b>g*0.98f && b>85;
                boolean greenFelt=g>r*1.12f && g>b*1.02f && g>62;
                if (white) type=1;
                else if (!blueFelt && !greenFelt && max>100 && max-min>55) type=2;
                else if (max<58 && min<34) type=3; // black ball
                mask[gy*gw+gx]=(byte)type;
            }
        }

        seen=new boolean[mask.length];
        List<Candidate> candidates=new ArrayList<>();
        float expected=tableW*step*0.030f;
        float minSize=Math.max(12f,expected*0.52f);
        float maxSize=expected*2.15f;
        for (int p=0; p<mask.length; p++) {
            if (mask[p]==0 || seen[p]) continue;
            int type=mask[p], head=0, tail=0;
            int minX=gw, minY=gh, maxX=0, maxY=0, sumX=0, sumY=0;
            queue[tail++]=p; seen[p]=true;
            while (head<tail) {
                int q=queue[head++], x=q%gw, y=q/gw;
                minX=Math.min(minX,x); maxX=Math.max(maxX,x);
                minY=Math.min(minY,y); maxY=Math.max(maxY,y);
                sumX+=x; sumY+=y;
                for (int dy=-1; dy<=1; dy++) for (int dx=-1; dx<=1; dx++) {
                    if (dx==0 && dy==0) continue;
                    int nx=x+dx, ny=y+dy;
                    if (nx<left || ny<top || nx>=gw || ny>=gh) continue;
                    int ni=ny*gw+nx;
                    if (!seen[ni] && mask[ni]==type) {
                        seen[ni]=true; queue[tail++]=ni;
                    }
                }
            }
            int bw=maxX-minX+1, bh=maxY-minY+1;
            float diameter=((bw+bh)*step)/2f;
            float ratio=(float)bw/bh;
            if (tail<7 || tail>500 || diameter<minSize || diameter>maxSize ||
                    ratio<0.58f || ratio>1.65f) continue;
            if (minX<=left+2 || maxX>=right-2 || minY<=top+2 || maxY>=bottom-2) continue;
            float cx=(sumX/(float)tail)*step;
            float cy=(sumY/(float)tail)*step;
            candidates.add(new Candidate(cx,cy,diameter/2f,type,tail));
        }

        // The cue ball is the largest near-white circular component.
        int cueIndex=-1, largestWhite=0;
        for (int i=0; i<candidates.size(); i++) {
            Candidate c=candidates.get(i);
            if (c.type==1 && c.pixels>largestWhite) {
                largestWhite=c.pixels; cueIndex=i;
            }
        }
        for (int i=0; i<candidates.size(); i++) {
            Candidate c=candidates.get(i);
            result.add(new Ball(c.x,c.y,c.radius,i==cueIndex));
        }
        int cueCount = 0;
        for (Ball ball : result) if (ball.cue) cueCount++;
        debugStatus = "Table found | balls=" + result.size() + " | cue=" + (cueCount > 0 ? "yes" : "no");
        return result;
    }
}
