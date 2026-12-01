package org.openarchive.telegram;
import org.junit.Test;
import static org.junit.Assert.*;
public class HistoryPagePolicyTest {
    @Test public void allMillionRowsRemainReachableWithBoundedWindows(){
        for(boolean search:new boolean[]{false,true}){
            int offset=0,loaded=0,total=1000003,max=0;
            while(offset+loaded<total){
                int n=HistoryPagePolicy.remaining(offset,loaded,total,search,40);
                if(n==0){offset+=loaded;loaded=0;continue;}
                loaded+=n;max=Math.max(max,loaded);
            }
            assertEquals(total,offset+loaded);
            assertEquals(HistoryPagePolicy.cap(search),max);
            assertEquals(0,HistoryPagePolicy.remaining(offset,loaded,total,search,40));
        }
    }
    @Test public void lastPartialPageAndOffsetAreRespected(){
        assertEquals(3,HistoryPagePolicy.remaining(100,40,143,true,40));
        assertEquals(0,HistoryPagePolicy.remaining(100,43,143,true,40));
        assertEquals(10,HistoryPagePolicy.remaining(0,190,999,true,40));
        assertEquals(0,HistoryPagePolicy.previous(125,false));
        assertEquals(600,HistoryPagePolicy.previous(1000,false));
    }
}
