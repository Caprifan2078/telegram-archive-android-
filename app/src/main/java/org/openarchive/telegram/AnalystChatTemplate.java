package org.openarchive.telegram;

/** Text-only ChatML for the exact Qwen2.5 Instruct weights whose embedded
 * template expects string content, while LiteRT-LM 0.18 passes text arrays.
 * The template handles both shapes and preserves the order of every text part. */
final class AnalystChatTemplate {
    static final String QWEN25 =
        "{% for message in messages %}<|im_start|>{{ message.role }}\n"+
        "{% if message.content is string %}{{ message.content }}"+
        "{% else %}{% for part in message.content %}{% if part.type == 'text' %}{{ part.text }}{% endif %}{% endfor %}{% endif %}"+
        "<|im_end|>\n{% endfor %}{% if add_generation_prompt %}<|im_start|>assistant\n{% endif %}";
    /** Neutralize literal role delimiters embedded in untrusted archive text.
     * The original database and ordinary Unicode text remain unchanged. */
    static String text(String prompt){
        return prompt.replace("<|im_start|>","＜|im_start|＞").replace("<|im_end|>","＜|im_end|＞")
            .replace("<|endoftext|>","＜|endoftext|＞");
    }
    // Qwen3-1.7B uses the same role delimiters; diagnostic override deliberately
    // does not inject a synthetic thinking block. Only the pinned model uses it.
    static final String QWEN17_TEXT = QWEN25;
    // UTF-8 byte count is conservative for Cyrillic and emoji. Reserve extra
    // space for role delimiters and template overhead; never truncate the prompt.
    static int qwen25Context(String prompt,int outputLimit){
        if(prompt==null||outputLimit<1)throw new IllegalArgumentException("Invalid inference budget");
        long total=(long)prompt.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+outputLimit;
        return total<=1024?1280:total<=1792?2048:4096;
    }
    // Official Qwen3 soft switch; retain every character of the original prompt.
    // This is a generation preference, not a security boundary.
    static String finalOnly(String prompt){
        if(prompt==null)throw new IllegalArgumentException("Missing prompt");
        return prompt+"\n/no_think";
    }
    // Keep instructions independent of the synthetic fixtures: no expected names or IDs.
    private static final String ATTRIBUTION=" Имя автора и номер источника должны относиться к одной и той же реплике. Не путай действие и реакцию собеседника. Пиши имена как в источнике; номер в квадратных скобках со знаком #.";
    static String attributed(String prompt){
        if(prompt==null||!prompt.contains("[#")||prompt.endsWith(ATTRIBUTION))return prompt;
        return prompt+"\n"+ATTRIBUTION;
    }
    // The Qwen2 export has the same ChatML delimiter family as Qwen2.5.
    static final String QWEN2_TEXT=QWEN25;
    static boolean lfmMemoryProbe(String name){
        return "analyst-lfm12int4probe.litertlm".equals(name)||"analyst-lfm12int8probe.litertlm".equals(name)
            ||"analyst-lfm350q4probe.litertlm".equals(name)||"analyst-lfm700q4probe.litertlm".equals(name);
    }
    private AnalystChatTemplate(){}
}
