package org.openarchive.telegram;

/** Limit the indexed candidate IDs before fetching message bodies. */
final class AnalystFtsEdgeQuery {
    private AnalystFtsEdgeQuery(){}
    static String sql(int limit,boolean recent,boolean bounded){
        if(limit<1||limit>28)throw new IllegalArgumentException("Invalid edge limit");
        String order=recent?"DESC":"ASC";
        String select="SELECT m.id,m.author,m.date_text,substr(m.body,1,321) FROM ";
        if(!bounded)return select+"messages_fts JOIN messages m ON m.id=messages_fts.docid WHERE messages_fts MATCH ? ORDER BY m.id "+order+" LIMIT "+limit;
        return select+"(SELECT docid FROM messages_fts WHERE messages_fts MATCH ? ORDER BY docid "+order+" LIMIT "+limit+
            ") f LEFT JOIN messages m ON m.id=f.docid ORDER BY f.docid "+order;
    }
}
