package org.openarchive.telegram;

/** Visual gallery: merge the two ordered covering-index streams before reading full rows.
 * Keep inner message joins so missing parent rows cannot change the legacy page boundary.
 * Only the selected window is hydrated; final order is explicit.
 */
final class MediaPageSql {
    private static final String IDS="SELECT a.id AS id,a.message_id AS message_id"+
        " FROM attachments a JOIN messages m ON a.message_id=m.id";
    static final String VISUAL_PAGE=
        "SELECT a.id AS id,a.message_id AS message_id,a.path,a.kind,m.author,m.date_text,m.body FROM ("+
        IDS+" WHERE a.kind='image' UNION ALL "+IDS+" WHERE a.kind='video'"+
        " ORDER BY message_id,id LIMIT ? OFFSET ?) picked"+
        " JOIN attachments a ON a.id=picked.id JOIN messages m ON a.message_id=m.id"+
        " ORDER BY picked.message_id,picked.id";
    private MediaPageSql(){}
}
