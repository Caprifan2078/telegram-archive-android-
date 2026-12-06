package org.openarchive.telegram;

/** Keep user language preference separate from the model's actual language. */
final class SpeechLanguagePolicy {
    static String normalize(String value){
        return "en".equals(value)?"en":"auto".equals(value)?"auto":"ru";
    }
    static boolean russianOnly(String model){return "gigaam".equals(model)||"gigaam_v4".equals(model);}
    static String effective(String model,String preferred){
        return russianOnly(model)?"ru":normalize(preferred);
    }
    static String whisperLanguage(String preferred){
        String value=normalize(preferred);
        return "auto".equals(value)?"":value;
    }
    static String label(String model,String preferred){
        if(russianOnly(model))return "Язык: русский (GigaAM)";
        switch(normalize(preferred)){
            case "en":return "Язык: английский";
            case "auto":return "Язык: автоматически";
            default:return "Язык: русский";
        }
    }
    static String shortLabel(String model,String preferred){
        switch(effective(model,preferred)){
            case "en":return "EN";
            case "auto":return "авто";
            default:return "RU";
        }
    }
    static int choice(String preferred){
        return "en".equals(normalize(preferred))?1:"auto".equals(normalize(preferred))?2:0;
    }
    static String fromChoice(int index){
        if(index==0)return "ru";
        if(index==1)return "en";
        if(index==2)return "auto";
        throw new IllegalArgumentException("Invalid language choice");
    }
    private SpeechLanguagePolicy(){}
}
