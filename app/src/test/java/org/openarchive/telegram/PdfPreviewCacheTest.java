package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public final class PdfPreviewCacheTest {
    @Test public void weightedLruKeepsRecentlyReadAndNeverExceedsLimits(){
        PdfPreviewCache<String,String> c=new PdfPreviewCache<>(10,3);
        c.put("a","A",4);c.put("b","B",4);assertEquals("A",c.get("a"));
        c.put("c","C",4);assertNull(c.get("b"));assertEquals("A",c.get("a"));assertEquals(8,c.bytes());
        c.put("d","D",1);c.put("e","E",1);assertEquals(3,c.size());assertEquals(6,c.bytes());
        c.clear();assertEquals(0,c.size());assertEquals(0,c.bytes());
    }
    @Test public void replacingAndRejectingOversizePreserveAccounting(){
        PdfPreviewCache<String,String> c=new PdfPreviewCache<>(10,2);
        c.put("a","A",4);c.put("a","AA",7);assertEquals(7,c.bytes());assertEquals(1,c.size());
        c.put("a","bad",11);c.put("b","B",0);assertEquals("AA",c.get("a"));assertNull(c.get("b"));
        c.put("b","B",3);assertEquals(10,c.bytes());c.put("c","C",10);
        assertNull(c.get("a"));assertNull(c.get("b"));assertEquals(10,c.bytes());assertEquals(1,c.size());
    }
    @Test public void seededStressMaintainsBoundedState(){
        PdfPreviewCache<Integer,Integer> c=new PdfPreviewCache<>(1024,16);
        java.util.Random random=new java.util.Random(284);
        for(int i=0;i<100000;i++){
            int k=random.nextInt(64);if(random.nextBoolean())c.put(k,k,1+random.nextInt(2048));
            else{Integer found=c.get(k);if(found!=null)assertEquals(k,found.intValue());}
            assertTrue(c.bytes()>=0&&c.bytes()<=1024);assertTrue(c.size()<=16);
        }
    }
}
