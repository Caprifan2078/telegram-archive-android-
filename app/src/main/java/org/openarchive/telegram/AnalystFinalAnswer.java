package org.openarchive.telegram;

/** Some exported model templates still emit literal thinking markers. Do not
 * accept citations or facts from a discarded reasoning block as final answers. */
final class AnalystFinalAnswer {
    private static final java.util.regex.Pattern THINK=java.util.regex.Pattern.compile("</?think>");
    static String clean(String raw){
        if(raw==null)return "";
        StringBuilder visible=new StringBuilder();
        int depth=0,from=0;
        java.util.regex.Matcher tags=THINK.matcher(raw);
        while(tags.find()){
            if(depth==0)appendVisible(visible,raw,from,tags.start());
            if(tags.group().equals("<think>"))depth++;
            else if(depth>0)depth--;
            from=tags.end();
        }
        if(depth==0)appendVisible(visible,raw,from,raw.length());
        String s=visible.toString().trim();
        // Native Gemma sometimes Markdown-escapes a literal citation hash.
        // Canonicalize only a complete numeric citation; the existing
        // provenance validator must still reject IDs absent from the prompt.
        s=s.replaceAll("\\[\\\\#([0-9]{1,18})\\]", "[#$1]");
        // Canonicalize explicit bare source references emitted by small models.
        // Never turn ordinary numbers or times into citations; unknown IDs remain unknown.
        return s.replaceAll("(?<![\\p{L}\\p{N}\\[＃])#([0-9]{1,18})(?![\\p{L}\\p{N}\\]])", "[#$1]");
    }
    /** Do not manufacture a citation by joining fragments across hidden reasoning. */
    private static void appendVisible(StringBuilder out,String raw,int from,int end){
        if(from>=end)return;
        if(out.length()>0&&!Character.isWhitespace(out.charAt(out.length()-1))&&!Character.isWhitespace(raw.charAt(from)))out.append(' ');
        out.append(raw,from,end);
    }
    private AnalystFinalAnswer(){}
}
