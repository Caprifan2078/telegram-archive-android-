package org.openarchive.telegram;

/** Hard bound for retained UI rows. All messages remain in SQLite. */
final class HistoryPagePolicy {
    static int cap(boolean search){return search?200:400;}
    static int remaining(int offset,int loaded,int total,boolean search,int page){
        if(offset<0||loaded<0||total<0||page<1)throw new IllegalArgumentException("Invalid window");
        long archiveRemaining=(long)total-offset-loaded;
        int windowRemaining=cap(search)-loaded;
        return (int)Math.max(0,Math.min(page,Math.min(archiveRemaining,windowRemaining)));
    }
    static int previous(int offset,boolean search){return Math.max(0,offset-cap(search));}
}
