package org.openarchive.telegram;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
public final class AnalystBlockNavigatorTest {
    @Test public void searchLiteralRussianAndExactIds(){
        List<String> notes=Arrays.asList("Блок 1\nАнна: встреча [#12]","Блок 2\nБорис: встреча [#123]","Блок 3\nВера: всё согласовано [#12] [#123]","Блок 4\nНЕТ");
        assertEquals(Arrays.asList(0,2),AnalystBlockNavigator.filter(notes,"#12",false));
        assertEquals(Arrays.asList(2),AnalystBlockNavigator.filter(notes,"[#12] #123",false));
        assertEquals(Arrays.asList(2),AnalystBlockNavigator.filter(notes,"ВЕРА все",false));
        assertEquals(Arrays.asList(1),AnalystBlockNavigator.filter(notes,"борис встреча",true));
        assertEquals(Collections.emptyList(),AnalystBlockNavigator.filter(notes,".*",false));
        assertEquals(Arrays.asList(0,1,2),AnalystBlockNavigator.filter(notes,"",true));
        assertEquals(Arrays.asList(0,1,2,3),AnalystBlockNavigator.filter(notes,null,false));
    }
    @Test public void referenceExtractionIsStableAndRejectsInvalidIds(){
        assertEquals(new LinkedHashSet<>(Arrays.asList(12L,123L)),AnalystBlockNavigator.references("[#12] [#123] [#12] [#0] [#-1] [#12345678901234567890]"));
    }
    @Test public void paginationCoversThousandBlocksWithoutOverflow(){
        List<String> notes=new ArrayList<>();
        for(int i=0;i<1000;i++)notes.add("Блок "+(i+1)+" [#"+(i+1)+"]");
        List<Integer> filtered=AnalystBlockNavigator.filter(notes,"",true);
        assertEquals(1000,filtered.size());
        int covered=0;
        for(int offset=0;offset<filtered.size();offset+=AnalystBlockNavigator.PAGE_SIZE){
            assertEquals(covered,AnalystBlockNavigator.start(offset,filtered.size()));
            covered=AnalystBlockNavigator.end(offset,filtered.size());
        }
        assertEquals(1000,covered);
        assertEquals(992,AnalystBlockNavigator.start(Integer.MAX_VALUE,1000));
        assertEquals(0,AnalystBlockNavigator.end(10,0));
    }
}
