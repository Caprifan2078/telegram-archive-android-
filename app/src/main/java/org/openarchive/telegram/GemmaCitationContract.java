package org.openarchive.telegram;

/** Model-facing syntax reminder, not an answer repair or fabricated citation. */
final class GemmaCitationContract {
    private static final String SUFFIX=" Сохраняй квадратные скобки и знак # в каждом номере источника: [#число].";
    private GemmaCitationContract(){}
    static String prepare(String prompt){
        if(prompt==null||!prompt.contains("[#"))return prompt;
        return AnalystPromptTail.insert(prompt,"\n"+SUFFIX);
    }
}
