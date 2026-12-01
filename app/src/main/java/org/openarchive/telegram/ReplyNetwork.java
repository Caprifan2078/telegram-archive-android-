package org.openarchive.telegram;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Actual imported reply links, never inferred from neighboring messages. */
final class ReplyNetwork {
    static final class Pair {
        final String sender,target;
        final long count;
        Pair(String sender,String target,long count){this.sender=sender;this.target=target;this.count=count;}
    }
    final long total,resolved;
    final List<Pair> top;
    ReplyNetwork(long total,long resolved,List<Pair> top){
        this.total=total;this.resolved=resolved;
        this.top=Collections.unmodifiableList(new ArrayList<>(top));
    }
    static ReplyNetwork empty(){return new ReplyNetwork(0,0,Collections.emptyList());}
    long missing(){return total-resolved;}
}
