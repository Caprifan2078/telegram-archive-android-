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
    private AnalystChatTemplate(){}
}
