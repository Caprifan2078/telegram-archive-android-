package org.openarchive.telegram;

/** Pick a cluster of distinct first-occurrence positions within a bounded SQL excerpt.
 * Positions are one-based SQLite code-point offsets; zero means absent. */
final class AnalystExcerptAnchor {
    private static final long WINDOW=180;
    private AnalystExcerptAnchor(){}
    static int choose(long[] positions){
        int best=-1,bestScore=0;
        for(int i=0;i<positions.length;i++){
            long at=positions[i];if(at<=0)continue;
            int score=0;
            for(int j=0;j<positions.length;j++){
                long next=positions[j];if(next<at||next-at>WINDOW)continue;
                boolean duplicate=false;
                for(int k=0;k<j;k++)if(positions[k]==next){duplicate=true;break;}
                if(!duplicate)score++;
            }
            if(score>bestScore||score==bestScore&&(best<0||at<positions[best])){best=i;bestScore=score;}
        }
        return best;
    }
}
