package org.openarchive.telegram;
public final class MediaSaveDocumentHostCheck {
    public static void main(String[] args){
        String[][] cases={
            {"report.PDF","application/pdf"},
            {"report.docx","application/vnd.openxmlformats-officedocument.wordprocessingml.document"},
            {"table.xlsx","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"},
            {"slides.pptx","application/vnd.openxmlformats-officedocument.presentationml.presentation"},
            {"bundle.zip","application/zip"},
            {"book.epub","application/epub+zip"}
        };
        int passed=0,total=0;
        for(String[] pair:cases)for(boolean force:new boolean[]{false,true}){
            MediaSavePolicy.Spec spec=MediaSavePolicy.plan("files/"+pair[0],"file",force);
            total++;
            if(pair[1].equals(spec.mime)&&pair[0].equals(spec.filename)&&spec.destination==MediaSavePolicy.Destination.DOWNLOADS)passed++;
        }
        total++;
        if(MediaSavePolicy.plan("files/unknown.zzz","file",false).mime.equals("application/octet-stream"))passed++;
        total++;
        if(MediaSavePolicy.plan("files/report.pdf","voice",false).destination==MediaSavePolicy.Destination.DOWNLOADS)passed++;
        total++;
        if(MediaCitation.format("Диалог","Анна","2026-01-02","/private/folder/report.pdf","file",42,7).contains("Тип: application/pdf"))passed++;
        System.out.println("Document MIME regression: "+passed+"/"+total);
        if(passed!=total)System.exit(1);
    }
}
