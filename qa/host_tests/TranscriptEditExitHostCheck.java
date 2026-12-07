package org.openarchive.telegram;

/** Exhaustive host regression, independent of Android and JUnit.
 * javac -d /tmp/qa281 app/src/main/java/org/openarchive/telegram/TranscriptEditExitGate.java qa/host_tests/TranscriptEditExitHostCheck.java
 * java -cp /tmp/qa281 org.openarchive.telegram.TranscriptEditExitHostCheck
 */
final class TranscriptEditExitHostCheck {
    // Reference state table: clean, writing, writing with Back, failed draft.
    static final int[][] NEXT={{1,0,0,0},{1,2,0,3},{2,2,0,3},{1,3,3,3}};
    static final int[][] RESULT={{0,1,0,0},{-1,2,0,0},{-1,2,1,0},{0,3,0,0}};
    static int invoke(TranscriptEditExitGate gate,int action){
        switch(action){
            case 0: try{gate.beginWrite();return 0;}catch(IllegalStateException ex){return -1;}
            case 1:return gate.requestExit().ordinal()+1;
            case 2:return gate.completed(true)?1:0;
            default:return gate.completed(false)?1:0;
        }
    }
    public static void main(String[] args){
        final int length=9,total=1<<(2*length);long steps=0;
        for(int word=0;word<total;word++){
            TranscriptEditExitGate gate=new TranscriptEditExitGate();int state=0;
            for(int i=0;i<length;i++){
                int action=(word>>(i*2))&3;
                if(invoke(gate,action)!=RESULT[state][action])throw new AssertionError(word+":"+i);
                state=NEXT[state][action];
                if(gate.unsaved()!=(state!=0))throw new AssertionError("unsaved "+word+":"+i);
                steps++;
            }
        }
        System.out.println("PASS "+total+" exhaustive sequences; "+steps+" transitions");
    }
}
