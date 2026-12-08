package org.openarchive.telegram;

import android.content.Context;
import android.database.Cursor;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import java.io.*;
import java.util.*;

/** Offline visual export. Every message is streamed from SQLite; original media are never modified. */
final class ConversationPdfExporter {
    private static final int WIDTH=595,HEIGHT=842,MARGIN=30,TOP=36,BOTTOM=794;
    static final int MAX_PAGES=2000;
    private static final long MAX_PREVIEW_BYTES=128L*1024*1024;
    private static final int INK=0xff172b3d,MUTED=0xff536879,BLUE=0xff286d9b;
    private final PdfDocument document=new PdfDocument();
    private final TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint graphics=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final ArrayList<Bitmap> pageBitmaps=new ArrayList<>();
    private PdfDocument.Page page;
    private int pageCount,y,previews,missing;
    private long previewBytes,previewNanos,visualCount;
    private boolean reducedResolution;
    enum MissingReason {
        NO_SOURCE("исходная папка не подключена"), FILE_MISSING("файл не найден"),
        DECODE("не удалось прочитать или декодировать"), BUDGET("достигнут лимит памяти PDF");
        final String text;
        MissingReason(String text){this.text=text;}
    }
    private final EnumMap<MissingReason,Integer> missingReasons=new EnumMap<>(MissingReason.class);
    private int previewHits,previewReads;
    private final PdfPreviewCache<List<String>,Bitmap> previewCache=new PdfPreviewCache<>(16L*1024*1024,64);
    private int bubbleColor=0xffedf4f8;
    private String lastDay="";
    static final class Result {
        final int pages,previews,missing,previewHits,previewReads;
        final long layoutNanos,previewNanos,writeNanos;
        final Map<MissingReason,Integer> missingReasons;
        final boolean reducedResolution;
        Result(int p,int v,int m,long layout,long preview,long write,int hits,int reads,Map<MissingReason,Integer> reasons,boolean reduced){pages=p;previews=v;missing=m;layoutNanos=layout;previewNanos=preview;writeNanos=write;previewHits=hits;previewReads=reads;missingReasons=Collections.unmodifiableMap(new EnumMap<>(reasons));reducedResolution=reduced;}
    }
    interface PreviewReader {MediaVisionInput.BitmapSample read(Context context,Uri uri,boolean video,java.util.concurrent.atomic.AtomicBoolean cancel)throws Exception;}
    private final PreviewReader previewReader;
    private final boolean optimizePreviews;
    private final PdfExportControl control;
    private ConversationPdfExporter(PreviewReader previewReader,boolean optimizePreviews,PdfExportControl control){this.previewReader=previewReader;this.optimizePreviews=optimizePreviews;this.control=control;}
    private void finishPage(){
        if(page==null)return;
        Canvas c=page.getCanvas();
        graphics.setColor(0xffdbe6ed);c.drawLine(MARGIN,814,WIDTH-MARGIN,814,graphics);
        String n=Integer.toString(pageCount);
        paint.setTextSize(10);paint.setTypeface(Typeface.DEFAULT);
        plain(c,n,(WIDTH-paint.measureText(n))/2,827,10,MUTED,false);
        document.finishPage(page);page=null;
        // Do not recycle bitmap pixels referenced by the native PDF document.
        // Drop Java references after completing the page; total decoded pixels are budgeted.
        pageBitmaps.clear();
    }
    private void nextPage()throws IOException{
        control.check();finishPage();
        if(pageCount>=MAX_PAGES)throw new IOException("Более "+MAX_PAGES+" страниц. Экспорт не завершён.");
        page=document.startPage(new PdfDocument.PageInfo.Builder(WIDTH,HEIGHT,++pageCount).create());
        Canvas c=page.getCanvas();c.drawColor(Color.WHITE);
        y=TOP;
    }
    private TextPaint configured(float size,int color,boolean bold){
        paint.setColor(color);paint.setTextSize(size);paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);return paint;
    }
    private void plain(Canvas c,String s,float x,float baseline,float size,int color,boolean bold){
        c.drawText(s,x,baseline,configured(size,color,bold));
    }
    private void ensure(int h)throws IOException{if(page==null||y+h>BOTTOM)nextPage();}
    private void background(int height,int color){
        graphics.setColor(color);page.getCanvas().drawRoundRect(MARGIN,y,WIDTH-MARGIN,y+height,8,8,graphics);
    }
    private void paragraph(String text,float size,boolean bold,int color,boolean card)throws IOException{
        if(text==null||text.isEmpty())return;
        for(int start=0;start<text.length();){
            control.check();
            int end=Math.min(text.length(),start+4000);
            if(end<text.length()&&Character.isHighSurrogate(text.charAt(end-1)))end--;
            CharSequence chunk=text.subSequence(start,end);
            int inset=card?12:0, width=WIDTH-2*(MARGIN+inset);
            TextPaint tp=configured(size,color,bold);
            StaticLayout layout=StaticLayout.Builder.obtain(chunk,0,chunk.length(),tp,width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(2,1f).build();
            int line=0;
            while(line<layout.getLineCount()){
                ensure(layout.getLineBottom(line)-layout.getLineTop(line)+8);
                int first=line,top=layout.getLineTop(first);
                while(line<layout.getLineCount()&&y+layout.getLineBottom(line)-top+8<=BOTTOM)line++;
                if(first==line)throw new IOException("Не удалось разместить сообщение");
                int h=layout.getLineBottom(line-1)-top;
                if(card)background(h+8,bubbleColor);
                // Rebuild only the visible lines: clipping a full layout can duplicate
                // off-page glyphs in PDF text extraction.
                CharSequence visible=layout.getText().subSequence(layout.getLineStart(first),layout.getLineEnd(line-1));
                StaticLayout vl=first==0&&line==layout.getLineCount()?layout:StaticLayout.Builder.obtain(visible,0,visible.length(),tp,width)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(2,1f).build();
                Canvas c=page.getCanvas();c.save();c.clipRect(MARGIN+inset,y+4,WIDTH-MARGIN-inset,y+4+h);
                c.translate(MARGIN+inset,y+4);vl.draw(c);c.restore();y+=h+8;
            }
            start=end;
        }
    }
    private void messageHeader(String author,String date)throws IOException{
        String day=date.length()>=10?date.substring(0,10):date;
        if(!day.equals(lastDay)){
            ensure(54);paragraph(day,10,true,BLUE,false);y+=3;lastDay=day;
        }
        ensure(46);
        bubbleColor=(author.hashCode()&1)==0?0xffedf4f8:0xfff1f5f1;
        paragraph((author.isEmpty()?"Неизвестный отправитель":author)+"  •  "+date,11,true,INK,true);
    }
    private static String kindLabel(String kind){
        switch(kind){
            case "image":return "Фото";
            case "round":return "Видеокружок";
            case "video":return "Видео";
            case "gif":return "Анимация";
            case "sticker":return "Стикер";
            case "voice":return "Голосовое сообщение";
            case "audio":return "Аудио";
            default:return "Вложение";
        }
    }
    private static String filename(String path){int slash=Math.max(path.lastIndexOf('/'),path.lastIndexOf('\\'));return path.substring(slash+1);}
    private static boolean visual(String path,String kind){
        String ext=PdfMediaPreview.extension(path);
        return "image".equals(kind)||"gif".equals(kind)||"sticker".equals(kind)||"round".equals(kind)||"video".equals(kind)||"tgs".equals(ext)||PdfMediaPreview.video(ext);
    }
    private static long countVisual(android.database.sqlite.SQLiteDatabase sql,PdfExportControl control)throws IOException{
        long n=0;
        // Match the exact attachment/legacy fallback used by the streaming export.
        String query="SELECT a.path,a.kind FROM attachments a JOIN messages m ON m.id=a.message_id "+
            "UNION ALL SELECT m.media,m.media_type FROM messages m WHERE m.media IS NOT NULL AND m.media<>'' "+
            "AND NOT EXISTS(SELECT 1 FROM attachments a WHERE a.message_id=m.id)";
        try(Cursor rows=sql.rawQuery(query,null)){
            while(rows.moveToNext()){
                control.check();if(visual(rows.getString(0),rows.getString(1)))n++;
            }
        }
        return n;
    }
    private void attachment(Context context,DocumentFolder folder,String path,String kind,boolean include)throws IOException{
        control.check();
        if(kind==null)kind="";
        String label=kindLabel(kind);
        if(path==null)path="";
        String ext=PdfMediaPreview.extension(path);
        boolean tgs="tgs".equals(ext);
        boolean sticker="sticker".equals(kind)||tgs;
        if(tgs)label=kindLabel("sticker");
        boolean video="round".equals(kind)||"video".equals(kind)||PdfMediaPreview.video(ext);
        boolean picture=visual(path,kind);
        MissingReason reason=folder==null||context==null?MissingReason.NO_SOURCE:
            previewBytes>=MAX_PREVIEW_BYTES?MissingReason.BUDGET:MissingReason.FILE_MISSING;
        Bitmap bitmap=null;
        if(include&&picture&&context!=null&&folder!=null&&previewBytes<MAX_PREVIEW_BYTES){
            long previewStart=System.nanoTime();
            Bitmap raw=null;
            try{
                List<String> cacheKey=Arrays.asList(kind,path);
                Bitmap cached=optimizePreviews?previewCache.get(cacheKey):null;
                if(cached!=null){
                    long bytes=cached.getAllocationByteCount();
                    if(bytes<=MAX_PREVIEW_BYTES-previewBytes){
                        bitmap=cached;previewBytes+=bytes;previewHits++;
                    }else reason=MissingReason.BUDGET;
                }else{
                    Uri uri=folder.resolve(path);
                    if(uri!=null){
                        previewReads++;
                        reason=MissingReason.DECODE;
                        java.util.concurrent.atomic.AtomicBoolean cancel=control.mediaCancellation();
                        MediaVisionInput.BitmapSample sample;
                        if(tgs)sample=PdfMediaPreview.sticker(context,uri,cancel);
                        else if(sticker&&video)sample=PdfMediaPreview.frame(context,uri,cancel);
                        else if(optimizePreviews&&"round".equals(kind))sample=PdfMediaPreview.round(context,uri,cancel);
                        else sample=previewReader.read(context,uri,video,cancel);
                        raw=sample.bitmap;
                        if(raw!=null){
                        if("round".equals(kind)&&sample.frames>1){
                            int frameWidth=raw.getWidth()/sample.frames;
                            Bitmap center=Bitmap.createBitmap(raw,frameWidth*(sample.frames/2),0,frameWidth,raw.getHeight());
                            if(center!=raw)raw.recycle();raw=center;
                        }
                        int maxEdge=Math.max(raw.getWidth(),raw.getHeight());
                        int preferred="image".equals(kind)?768:480;
                        int targetEdge=PdfPreviewBudget.edge(MAX_PREVIEW_BYTES,visualCount,preferred);
                        if(targetEdge<preferred&&maxEdge>targetEdge)reducedResolution=true;
                        if(maxEdge>targetEdge){Bitmap scaled=Bitmap.createScaledBitmap(raw,Math.max(1,raw.getWidth()*targetEdge/maxEdge),Math.max(1,raw.getHeight()*targetEdge/maxEdge),true);if(scaled!=raw)raw.recycle();raw=scaled;}
                        long bytes=raw.getAllocationByteCount();
                        if(bytes<=MAX_PREVIEW_BYTES-previewBytes){
                            // Count each drawn preview conservatively even on a cache hit.
                            if(optimizePreviews)previewCache.put(cacheKey,raw,bytes);
                            bitmap=raw;previewBytes+=bytes;raw=null;
                        }else reason=MissingReason.BUDGET;
                        }
                    }
                }
            }catch(Exception|LinkageError ignored){reason=MissingReason.DECODE;/* Explicit fallback below. */}
            finally{
                if(raw!=null&&!raw.isRecycled())raw.recycle();
                previewNanos+=System.nanoTime()-previewStart;
            }
        }
        control.check();
        if(bitmap==null){
            if(include&&picture){missing++;missingReasons.merge(reason,1,Integer::sum);label+=" • превью недоступно: "+reason.text;}
            paragraph(label+" — "+(path.isEmpty()?"путь отсутствует":filename(path)),10,false,MUTED,true);
            return;
        }
        boolean round="round".equals(kind);
        boolean compact=round||sticker;
        // Sticker and round previews are small inline media, not full-width photographs.
        float maxW=round?132:sticker?120:WIDTH-2*MARGIN-24,maxH=round?132:sticker?120:420;
        float factor=Math.min(maxW/bitmap.getWidth(),maxH/bitmap.getHeight());
        float bw=bitmap.getWidth()*factor,bh=bitmap.getHeight()*factor;
        if(round){bw=bh=Math.min(bw,bh);}
        String caption=label+(video?" • кадры без звука":"")+" — "+filename(path);
        // Keep ordinary filenames and their previews together on one page.
        TextPaint cp=configured(10,BLUE,true);
        int captionHeight=StaticLayout.Builder.obtain(caption,0,caption.length(),cp,WIDTH-2*(MARGIN+12))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(2,1f).build().getHeight()+8;
        ensure((int)Math.ceil(bh)+10+Math.min(captionHeight,BOTTOM-TOP-(int)Math.ceil(bh)-10));
        paragraph(caption,10,true,BLUE,true);
        ensure((int)Math.ceil(bh)+10);
        Canvas c=page.getCanvas();
        float left=compact?MARGIN+12:MARGIN+12+(WIDTH-2*MARGIN-24-bw)/2,top=y+5;
        if(compact){
            graphics.setColor(bubbleColor);
            c.drawRoundRect(MARGIN,y,left+bw+12,y+(int)Math.ceil(bh)+10,8,8,graphics);
        }else background((int)Math.ceil(bh)+10,bubbleColor);
        RectF dest=new RectF(left,top,left+bw,top+bh);
        c.save();
        Path mask=new Path();if(round)mask.addOval(dest,Path.Direction.CW);else mask.addRoundRect(dest,6,6,Path.Direction.CW);
        c.clipPath(mask);
        Rect source=null;
        if(round){int side=Math.min(bitmap.getWidth(),bitmap.getHeight());int x=(bitmap.getWidth()-side)/2,yy=(bitmap.getHeight()-side)/2;source=new Rect(x,yy,x+side,yy+side);}
        c.drawBitmap(bitmap,source,dest,graphics);c.restore();
        pageBitmaps.add(bitmap);previews++;y+=(int)Math.ceil(bh)+10;
    }
    // Published re-imports preserve every existing message and attachment (MessageDb.assertSafeReimport).
    // New rows can still appear between CursorWindow fills. Reject count changes rather than hold
    // a write transaction while decoding media. This is not a general database snapshot.
    private static long[] sourceCounts(android.database.sqlite.SQLiteDatabase sql)throws IOException{
        try(Cursor c=sql.rawQuery("SELECT (SELECT count(*) FROM messages),(SELECT count(*) FROM attachments)",null)){
            if(!c.moveToFirst())throw new IOException("Не удалось проверить переписку");
            return new long[]{c.getLong(0),c.getLong(1)};
        }
    }
    static int write(MessageDb db,String title,OutputStream output)throws IOException{
        return write(db,title,output,null,null,false).pages;
    }
    static Result write(MessageDb db,String title,OutputStream output,Context context,DocumentFolder folder,boolean include)throws IOException{
        return write(db,title,output,context,folder,include,null);
    }
    interface Progress {void update(int processed,int total,String phase);}
    static Result write(MessageDb db,String title,OutputStream output,Context context,DocumentFolder folder,boolean include,Progress progress)throws IOException{
        return write(db,title,output,context,folder,include,progress,MediaVisionInput::readBitmap,true);
    }
    static Result write(MessageDb db,String title,OutputStream output,Context context,DocumentFolder folder,boolean include,Progress progress,PdfExportControl control)throws IOException{
        return write(db,title,output,context,folder,include,progress,MediaVisionInput::readBitmap,true,control);
    }
    // The test seam allows paired measurement against the legacy preview pipeline.
    static Result write(MessageDb db,String title,OutputStream output,Context context,DocumentFolder folder,boolean include,Progress progress,PreviewReader reader)throws IOException{
        return write(db,title,output,context,folder,include,progress,reader,false);
    }
    static Result write(MessageDb db,String title,OutputStream output,Context context,DocumentFolder folder,boolean include,Progress progress,PreviewReader reader,boolean optimize)throws IOException{
        return write(db,title,output,context,folder,include,progress,reader,optimize,new PdfExportControl());
    }
    static Result write(MessageDb db,String title,OutputStream output,Context context,DocumentFolder folder,boolean include,Progress progress,PreviewReader reader,boolean optimize,PdfExportControl control)throws IOException{
        control.check();
        ConversationPdfExporter e=new ConversationPdfExporter(reader,optimize,control);
        long started=System.nanoTime();
        try{
            e.nextPage();
            android.database.sqlite.SQLiteDatabase sql=db.getReadableDatabase();
            long[] initial=sourceCounts(sql);
            if(initial[0]>Integer.MAX_VALUE)throw new IOException("Слишком много сообщений для PDF");
            int count=0,total=(int)initial[0];
            if(progress!=null)progress.update(0,total,"Подготовка страниц");
            if(include&&context!=null&&folder!=null)e.visualCount=countVisual(sql,control);
            // A second ordered cursor keeps multi-attachment messages complete without N+1 queries.
            try(Cursor rows=sql.rawQuery("SELECT id,author,date_text,body,media,media_type FROM messages ORDER BY id",null);
                Cursor attachments=sql.rawQuery("SELECT message_id,path,kind FROM attachments ORDER BY message_id,id",null)){
                boolean has=attachments.moveToFirst();
                while(rows.moveToNext()){
                    control.check();
                    long id=rows.getLong(0);String author=rows.isNull(1)?"":rows.getString(1),date=rows.isNull(2)?"":rows.getString(2);
                    String body=rows.isNull(3)?"":rows.getString(3);
                    e.messageHeader(author,date);e.paragraph(body,12,false,INK,true);
                    while(has&&attachments.getLong(0)<id)has=attachments.moveToNext();
                    boolean found=false;
                    while(has&&attachments.getLong(0)==id){
                        e.attachment(context,folder,attachments.getString(1),attachments.getString(2),include);
                        found=true;has=attachments.moveToNext();
                    }
                    if(!found&&!rows.isNull(4)&&!rows.getString(4).isEmpty())e.attachment(context,folder,rows.getString(4),rows.getString(5),include);
                    e.y+=5;count++;
                    if(progress!=null&&(count==total||count%10==0))progress.update(count,total,"Подготовка страниц");
                }
            }
            control.check();
            if(count!=total||!Arrays.equals(initial,sourceCounts(sql)))
                throw new IOException("Переписка изменилась во время экспорта. Дождись завершения импорта и повтори сохранение PDF.");
            if(count==0)e.paragraph("В переписке нет сообщений.",11,false,INK,false);
            if(include&&e.missing>0){
                e.y+=8;e.paragraph("Превью не удалось встроить: "+e.missing+". Все сообщения сохранены.",10,false,MUTED,false);
                for(Map.Entry<MissingReason,Integer> reason:e.missingReasons.entrySet())
                    e.paragraph(reason.getKey().text+": "+reason.getValue(),10,false,MUTED,false);
            }
            if(e.reducedResolution)e.paragraph("Для большой переписки разрешение части превью уменьшено, чтобы сохранить больше вложений.",10,false,MUTED,false);
            if(progress!=null)progress.update(count,total,"Запись PDF");
            control.check();
            e.finishPage();long writeStart=System.nanoTime();
            e.document.writeTo(output);output.flush();
            control.check();long ended=System.nanoTime();
            return new Result(e.pageCount,e.previews,e.missing,Math.max(0,writeStart-started-e.previewNanos),e.previewNanos,ended-writeStart,e.previewHits,e.previewReads,e.missingReasons,e.reducedResolution);
        }catch(OutOfMemoryError memory){throw new IOException("Недостаточно памяти для PDF. Попробуй текстовый экспорт. Исходная переписка сохранена.",memory);}
        finally{try{e.finishPage();}finally{try{e.document.close();}finally{e.previewCache.clear();}}}
    }
}
