package org.openarchive.telegram;

/** Experimental bounded layout for the pinned Qwen 0.6B INT4 model. */
final class AnalystScanLayout {
    static final int PART=460, MICRO=640, NOTE=400;
    private AnalystScanLayout(){}
    /** Move back only to a natural boundary, never skip any original characters.
     * Both the logical code-point cap and the UTF-16 prompt cap remain strict. */
    static int end(String raw,int from,int codePoints,int utf16){
        if(from<0||from>=raw.length()||codePoints<1||utf16<2)throw new IllegalArgumentException("Invalid fragment");
        int to=from;
        for(int n=0;n<codePoints&&to<raw.length();n++){
            int width=Character.charCount(raw.codePointAt(to));
            if(to-from+width>utf16)break;
            to+=width;
        }
        if(to==raw.length())return to;
        // If a natural boundary is available, prefer a complete sentence over
        // cutting a name or date. Keep at least half the candidate fragment.
        int sentence=-1,space=-1,min=from+(to-from)/2;
        for(int i=from;i<to;){
            int cp=raw.codePointAt(i);i+=Character.charCount(cp);
            if(i<min)continue;
            if(cp=='\n'||cp=='\r'||((cp=='.'||cp=='!'||cp=='?'||cp==0x2026)&&i<raw.length()&&Character.isWhitespace(raw.codePointAt(i))))sentence=i;
            if(i>=from+(to-from)*3/4&&(Character.isWhitespace(cp)||Character.isSpaceChar(cp)))space=i;
        }
        return sentence>from?sentence:space>from?space:to;
    }
}
