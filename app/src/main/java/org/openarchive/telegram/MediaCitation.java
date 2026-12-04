package org.openarchive.telegram;

/** Explicitly local archive coordinates, not fabricated Telegram links.
 * Never includes storage paths, chat keys or message body. */
final class MediaCitation {
    private MediaCitation(){}
    static String format(String chat,String author,String date,String path,String kind,long messageId,long attachmentId){
        if(messageId<=0||attachmentId<=0)throw new IllegalArgumentException("Invalid local media ID");
        MediaSavePolicy.Spec file=MediaSavePolicy.plan(path,kind,true);
        return "Архив: "+clean(chat,"Архив")+"\nУчастник: "+clean(author,"Неизвестен")+
            "\nДата из экспорта: "+clean(date,"Неизвестна")+"\nИмя для сохранения: "+clean(file.filename,"file")+
            "\nТип: "+clean(file.mime,"application/octet-stream")+"\nЛокальный ID сообщения: "+messageId+
            "\nЛокальный ID вложения: "+attachmentId+"\nID относятся к локальному архиву, не являются ссылкой Telegram.";
    }
    private static String clean(String value,String fallback){
        if(value==null)return fallback;
        String s=value.replaceAll("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]"," ").trim();
        if(s.isEmpty())return fallback;
        int n=s.codePointCount(0,s.length());
        return n>160?s.substring(0,s.offsetByCodePoints(0,160))+"…":s;
    }
}
