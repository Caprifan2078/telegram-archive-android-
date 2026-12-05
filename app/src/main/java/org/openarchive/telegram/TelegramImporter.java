package org.openarchive.telegram;

import android.content.ContentResolver;
import android.database.sqlite.SQLiteDatabase;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.jsoup.select.Evaluator;
import org.jsoup.select.Selector;
import java.util.regex.Pattern;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** Parse each HTML part once; create indexed media references without copying any media bytes. */
class TelegramImporter {
    private static final Pattern MEDIA_PATTERN_1=Pattern.compile(".*\\.(mp4|mov|m4v|webm|mkv)$");
    private static final Pattern MEDIA_PATTERN_2=Pattern.compile(".*\\.(ogg|opus|mp3|m4a|wav|flac|aac|wma)$");
    private static final Pattern MEDIA_PATTERN_3=Pattern.compile(".*\\.(jpg|jpeg|png|webp|heic|bmp|gif|apng)$");
    private static final Pattern MEDIA_PATTERN_4=Pattern.compile(".*\\.(ogg|opus)(?:[?#].*)?$");
    private static final Pattern MEDIA_PATTERN_5=Pattern.compile(".*\\.tgs(?:[?#].*)?$");
    private static final Pattern MEDIA_PATTERN_6=Pattern.compile(".*\\.gif(?:[?#].*)?$");
    private static final Pattern MEDIA_PATTERN_7=Pattern.compile(".*\\.(mp4|mov|m4v|webm|mkv|ogg|opus|mp3|m4a|wav|flac|aac|wma|jpg|jpeg|png|gif|webp|heic|bmp|apng|tgs|pdf|zip|rar|7z|doc|docx|xls|xlsx|ppt|pptx|txt|csv|json|xml|apk|epub|db|sqlite|psd|ai|exe|torrent|rtf|odt|ods|odp)$");
    interface Progress { void post(String text); default void checkpoint(){} }
    // Evaluators may cache traversal state. Keep them local to one import thread.
    private static final class HtmlSelectors {
        final Evaluator from=Selector.evaluatorOf(".body .from_name"),
            date=Selector.evaluatorOf(".body .date.details, .date.details"),
            text=Selector.evaluatorOf(".body .text"),
            service=Selector.evaluatorOf(".body .details, .body"),
            reply=Selector.evaluatorOf(".reply_to a[href], .reply_to_details a[href]"),
            links=Selector.evaluatorOf(".body a[href],.body video[src],.body audio[src],.body source[src]"),
            pictures=Selector.evaluatorOf(".body .media_wrap img[src],.body .photo_wrap img[src],.body .sticker_wrap img[src]");
    }
    static final class Media {
        final String path, kind;
        Media(String p,String k){path=p;kind=k;}
    }
    static int importFiles(ContentResolver resolver,DocumentFolder folder,MessageDb helper,Progress progress) throws Exception {
        long started=android.os.SystemClock.elapsedRealtime();
        progress.checkpoint();
        List<DocumentFolder.Entry> parts=folder.htmlParts();
        progress.checkpoint();
        if(parts.isEmpty())throw new IllegalArgumentException("Не найдены messages.html. Выбери папку с распакованным экспортом.");
        SQLiteDatabase d=helper.getWritableDatabase();helper.clearStage(d);
        int saved=0,failures=0,mediaCount=0;
        String lastAuthor="";
        HtmlSelectors selectors=new HtmlSelectors();
        for(int f=0;f<parts.size();f++){
            progress.checkpoint();
            DocumentFolder.Entry entry=parts.get(f);
            progress.post("Импорт "+(f+1)+" из "+parts.size()+": "+entry.name+" · "+saved+" сообщений");
            try(InputStream stream=resolver.openInputStream(folder.uriFor(entry.id))){
                if(stream==null)throw new IllegalStateException("Файл недоступен");
                String authorCandidate=lastAuthor;int written=0,medias=0;
                long lastProgress=android.os.SystemClock.elapsedRealtime();
                d.beginTransaction();
                try(TelegramHtmlStream messages=new TelegramHtmlStream(stream);MessageDb.StageWriter writer=new MessageDb.StageWriter(d)){
                    Element msg;boolean found=false;
                    while((msg=messages.next())!=null){
                        progress.checkpoint();
                        found=true;
                        Element from=msg.selectFirst(selectors.from);
                        Element date=msg.selectFirst(selectors.date);
                        Element content=msg.selectFirst(selectors.text);
                        boolean service=msg.hasClass("service");
                        authorCandidate=TelegramAuthorPolicy.nextAuthor(authorCandidate,from==null?null:from.text(),service);
                        String when=date==null?"":date.hasAttr("title")?date.attr("title"):date.text();
                        String body=content==null?"":content.wholeText().trim();
                        if(body.isEmpty()&&content!=null)body=content.text();
                        List<Media> media=findMedia(msg,selectors);
                        if(service&&body.isEmpty()){
                            Element event=msg.selectFirst(selectors.service);
                            if(event!=null)body=event.text();
                        }
                        if(!body.isEmpty()||!media.isEmpty()){
                            Media first=media.isEmpty()?null:media.get(0);
                            long messageId=writer.stage(TelegramAuthorPolicy.stageAuthor(authorCandidate,service),when,body,first==null?null:first.path,first==null?"":first.kind);
                            long telegramId=TelegramReplyPolicy.sourceMessageId(msg.id());
                            if(telegramId>0)writer.telegramId(messageId,telegramId);
                            Element replyAnchor=msg.selectFirst(selectors.reply);
                            if(replyAnchor!=null){
                                long target=TelegramReplyPolicy.replyTargetFromHref(replyAnchor.attr("href"));
                                if(target>0)writer.reply(messageId,target);
                            }
                            for(Media a:media){writer.attachment(messageId,a.path,a.kind);medias++;}
                            written++;
                            if((written&127)==0){
                                long now=android.os.SystemClock.elapsedRealtime();
                                if(now-lastProgress>=750){
                                    lastProgress=now;
                                    progress.post("Читаю HTML "+(f+1)+" из "+parts.size()+": "+(saved+written)+" сообщений · "+(mediaCount+medias)+" вложений");
                                }
                            }
                        }
                    }
                    if(!found)throw new IllegalArgumentException("В HTML не найдено сообщений");
                    progress.checkpoint();d.setTransactionSuccessful();
                }finally{d.endTransaction();}
                lastAuthor=authorCandidate;saved+=written;mediaCount+=medias;
            }catch(Exception ex){
                ImportCancellation.rethrowIfCancelled(ex);progress.checkpoint();
                failures++;progress.post("Не прочитан "+entry.name+": "+ex.getMessage());
            }
        }
        if(saved==0)throw new IllegalStateException("Нет импортированных сообщений. Прежняя база сохранена.");
        if(failures>0)throw new IllegalStateException("Не удалось прочитать "+failures+" HTML-частей. Прошлая база сохранена — проверь файлы.");
        long stagedAt=android.os.SystemClock.elapsedRealtime();
        progress.post("Создаю поисковый индекс и каталог медиа…");
        progress.checkpoint();helper.publishStaged(d);
        android.util.Log.i("ImportPerf","html_parts="+parts.size()+" messages="+saved+" attachments="+mediaCount+
            " parse_stage_ms="+(stagedAt-started)+" publish_index_ms="+(android.os.SystemClock.elapsedRealtime()-stagedAt));
        progress.post("Готово: "+saved+" сообщений · "+mediaCount+" вложений"+(failures>0?" · файлов с ошибками: "+failures:""));
        return saved;
    }
    /** Index all original media links, excluding thumbnail/avatar-only HTML decorations. */
    static List<Media> findMedia(Element msg){return findMedia(msg,new HtmlSelectors());}
    private static List<Media> findMedia(Element msg,HtmlSelectors selectors){
        LinkedHashMap<String,Media> found=new LinkedHashMap<>();
        Elements files=msg.select(selectors.links);
        for(Element el:files){
            String path=el.hasAttr("href")?el.attr("href"):el.attr("src");
            if(!supported(path)||isPreview(path))continue;
            found.putIfAbsent(path,new Media(path,classify(path,el)));
        }
        // Some exports embed stickers as a direct src, without a downloadable anchor.
        // Include native TGS/WebM stickers; avoid indexing photo previews twice.
        for(Element e:msg.select(selectors.pictures)){
            String path=e.attr("src");
            String low=path.toLowerCase(Locale.ROOT).split("[?#]",2)[0];
            boolean sticker=e.closest(".sticker_wrap")!=null;
            boolean nativeSticker=sticker&&(low.endsWith(".tgs")||low.endsWith(".webm"));
            if(!supported(path)||isPreview(path)||(!isPicture(path)&&!nativeSticker))continue;
            // A linked image is normally a preview of the href asset already collected.
            // Do not reject other independent, unlinked photos just because a media item exists.
            Element anchor=e.closest("a[href]");
            if(anchor!=null&&supported(anchor.attr("href"))&&!nativeSticker)continue;
            found.putIfAbsent(path,new Media(path,classify(path,e)));
        }
        return new ArrayList<>(found.values());
    }
    private static boolean isPicture(String p){return p.toLowerCase(Locale.ROOT).split("[?#]",2)[0].matches(".*\\.(png|jpg|jpeg|webp|gif|heic|bmp|apng)$");}
    static String kindFromExtension(String path){
        String s=path.toLowerCase(Locale.ROOT).split("[?#]",2)[0];
        if(MEDIA_PATTERN_1.matcher(s).matches())return "video";
        if(MEDIA_PATTERN_2.matcher(s).matches())return "audio";
        if(MEDIA_PATTERN_3.matcher(s).matches())return "image";
        return "file";
    }
    static String classify(String path,Element node){
        String low=path.toLowerCase(Locale.ROOT);
        String base=kindFromExtension(path);
        boolean voice=low.contains("voice_messages")||low.contains("voice_message")||low.contains("audio_message")||low.contains("voice_note")
            || ((MEDIA_PATTERN_4.matcher(low).matches()||low.endsWith(".ogg")||low.endsWith(".opus"))
                &&!low.contains("music")&&!low.contains("songs/"));
        boolean round=low.contains("round_video")||low.contains("video_message")||low.contains("video_note");
        boolean sticker=low.startsWith("stickers/")||low.contains("/stickers/")||MEDIA_PATTERN_5.matcher(low).matches();
        boolean gif=MEDIA_PATTERN_6.matcher(low).matches()||low.startsWith("animations/")||low.startsWith("gifs/")||low.startsWith("animated/")||low.contains("/animations/")||low.contains("/gifs/")||low.contains("/animated/")||low.contains("animation")&&low.endsWith(".mp4");
        for(Element p=node;p!=null;p=p.parent()){
            String cls=p.className().toLowerCase(Locale.ROOT);
            if(cls.contains("voice_message")||cls.contains("voice_note")||cls.contains("audio_message"))voice=true;
            if(cls.contains("round_video")||cls.contains("video_message")||cls.contains("video_note"))round=true;
            if(cls.contains("sticker"))sticker=true;
            if(cls.contains("gif")||cls.contains("animation")||cls.contains("animated"))gif=true;
            if(p.hasClass("message"))break;
        }
        // Semantic media types take precedence over their physical container/extension.
        if(sticker)return "sticker";
        if("video".equals(base))return round?"round":gif?"gif":"video";
        if("audio".equals(base))return voice?"voice":"audio";
        if("image".equals(base)&&gif)return "gif";
        return base;
    }
    static boolean supported(String path){
        if(path==null||path.isEmpty()||path.startsWith("/")||path.contains(":")||path.startsWith("#"))return false;
        String s=path.toLowerCase(Locale.ROOT).split("[?#]",2)[0];
        return MEDIA_PATTERN_7.matcher(s).matches();
    }
    private static boolean isPreview(String path){
        String s=path.toLowerCase(Locale.ROOT).split("[?#]",2)[0];
        return s.contains("_thumb.")||s.contains("_thumb_")||s.contains("thumbnail.");
    }
}
