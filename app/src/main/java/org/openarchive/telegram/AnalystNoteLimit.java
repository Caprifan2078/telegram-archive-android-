package org.openarchive.telegram;

/** Strict UTF-16 budget. Never split a surrogate pair or a citation marker. */
final class AnalystNoteLimit {
    static String clip(String value,int budget){
        if(budget<1)throw new IllegalArgumentException("Invalid note budget");
        if(value==null)return "";
        if(value.length()<=budget)return value;
        int end=budget-1;
        if(end>0&&Character.isHighSurrogate(value.charAt(end-1)))end--;
        int open=value.lastIndexOf("[#",end-1);
        if(open>=0&&open<end){
            int close=value.indexOf(']',open+2);
            if(close>=end||close<0)end=open;
        }
        // A cut between '[' and '#' must not leave the marker prefix.
        if(end>0&&value.charAt(end-1)=='['&&value.charAt(end)=='#')end--;
        return value.substring(0,end)+"…";
    }
    private AnalystNoteLimit(){}
}
