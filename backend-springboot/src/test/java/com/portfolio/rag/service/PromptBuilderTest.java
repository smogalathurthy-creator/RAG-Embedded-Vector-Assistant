package com.portfolio.rag.service;

import com.portfolio.rag.TestFixtures;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PromptBuilderTest {

    private final PromptBuilder builder = new PromptBuilder();

    @Test
    void buildsSystemHistoryAndNumberedContext() {
        List<ChatMessage> history = List.of(UserMessage.from("hi"), AiMessage.from("hello"));
        List<ChatMessage> messages = builder.buildRagPrompt("What are PTO policies?",
                List.of(TestFixtures.scored("c1", "HRPolicy.pdf", 12, "15 PTO days", 0.9)), history);

        assertThat(messages).hasSize(4);
        SystemMessage system = (SystemMessage) messages.getFirst();
        assertThat(system.text()).contains("You are an enterprise knowledge assistant.")
                .contains("Answer only from provided context.")
                .contains(PromptBuilder.NO_ANSWER)
                .contains("Return sources whenever available.");
        String user = ((UserMessage) messages.getLast()).singleText();
        assertThat(user).contains("[1] Source: HRPolicy.pdf (page 12)").contains("15 PTO days")
                .endsWith("Question: What are PTO policies?");
    }

    @Test
    void buildsRewritePrompt() {
        List<ChatMessage> messages = builder.buildRewritePrompt("and contractors?", List.of(UserMessage.from("PTO?")));
        assertThat(messages).hasSize(3);
        assertThat(((UserMessage) messages.getLast()).singleText()).contains("and contractors?");
    }
}
