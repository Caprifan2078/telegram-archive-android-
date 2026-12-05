package org.openarchive.telegram;

/** Keep adapter instructions before the final completion cue. Only exact
 * app-generated last lines are recognized; never remove archive evidence. */
final class AnalystPromptTail {
    private AnalystPromptTail(){}
    private static int cueStart(String prompt){
        int i=prompt.lastIndexOf('\n');
        if(i<0)return -1;
        switch(prompt.substring(i+1)){
            case "Ответ:":
            case "Итог:":
            case "Конспект:":
            case "Краткий ответ:":
            case "Итоговый ответ с номерами источников [#число]:":
                return i;
            default:return -1;
        }
    }
    /** instruction is one complete line, including its initial newline. */
    static String insert(String prompt,String instruction){
        if(prompt==null||instruction==null||!instruction.startsWith("\n")||instruction.indexOf('\n',1)>=0)
            throw new IllegalArgumentException("Expected one instruction line");
        if(prompt.endsWith(instruction)||prompt.contains(instruction+"\n"))return prompt;
        int cue=cueStart(prompt);
        return cue<0?prompt+instruction:prompt.substring(0,cue)+instruction+prompt.substring(cue);
    }
}
