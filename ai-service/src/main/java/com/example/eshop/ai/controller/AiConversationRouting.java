package com.example.eshop.ai.controller;

import java.util.Locale;

/** Recognizes capability questions without diverting business operation requests. */
public final class AiConversationRouting {

    private AiConversationRouting() {}

    public static boolean asksLiveData(String message) {
        return message != null && message.toLowerCase(Locale.ROOT).matches("(?s).*(product|stock|inventory|order|payment|return|refund|notification|categor|brand|permission|microservice|service status|tool|ផលិតផល|ស្តុក|បញ្ជាទិញ|ទូទាត់|ត្រឡប់|ជូនដំណឹង|ម៉ាក|សេវាកម្ម).*" );
    }

    /** A procedural help question may mention payment/order nouns without requesting records. */
    public static boolean asksGuidance(String message) {
        if (message == null) return false;
        String text=message.toLowerCase(Locale.ROOT);
        if (text.matches("(?s).*(status|verified|current price|how many|latest order|ស្ថានភាព|តម្លៃ|ប៉ុន្មាន|ផ្ទៀងផ្ទាត់).*")) return false;
        return text.matches("(?s).*(what should i do|how (do|can|should) i|explain|តើខ្ញុំគួរធ្វើដូចម្តេច|របៀប|ពន្យល់).*" );
    }

    public static boolean isConversation(String message) {
        if (message == null) {
            return false;
        }

        String text = message.trim().toLowerCase(Locale.ROOT);

        if (text.matches(
                "(hi|hello|hey|good morning|good afternoon|good evening|"
                        + "thanks|thank you|សួស្តី|ជំរាបសួរ)[!?. ]*"
        )) {
            return true;
        }

        text = text.replaceFirst("^(hi|hello|hey)[!,.? ]+", "");

        return text.matches(
                "(can|could|will) you help( me)?"
                        + "( (manage|with|run)( my)? (shop|store|business))?"
                        + "[!?. ]*"
        )
                || text.matches(
                "(what can you do|how can you help( me)?|"
                        + "how are you|who are you)[!?. ]*"
        );
    }
}