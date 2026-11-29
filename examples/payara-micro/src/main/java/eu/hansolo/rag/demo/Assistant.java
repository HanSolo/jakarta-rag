package eu.hansolo.rag.demo;

import dev.langchain4j.service.Result;


public interface Assistant {
    Result<String> chat(String userMessage);
}
