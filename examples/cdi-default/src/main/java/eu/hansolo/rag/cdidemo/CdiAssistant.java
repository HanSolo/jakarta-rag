package eu.hansolo.rag.cdidemo;

import dev.langchain4j.cdi.spi.RegisterAIService;
import dev.langchain4j.service.Result;
import dev.langchain4j.service.SystemMessage;


/**
 * The point of this module: no retriever is declared anywhere. "#default" makes langchain4j-cdi look up the default RetrievalAugmentor bean,
 * which comes from rag-cdi-core. The chat model is the one configured as "chat-model" in microprofile-config.properties.
 */
@RegisterAIService(chatModelName = "chat-model", retrievalAugmentorName = "#default")
public interface CdiAssistant {
    @SystemMessage("Answer using only the provided information. If the answer is not in it, say that you do not know.")
    Result<String> chat(String question);
}
