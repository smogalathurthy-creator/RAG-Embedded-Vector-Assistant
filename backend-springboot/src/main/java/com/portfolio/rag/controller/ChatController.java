package com.portfolio.rag.controller;

import com.portfolio.rag.dto.ChatHistoryDto;
import com.portfolio.rag.dto.ChatRequest;
import com.portfolio.rag.dto.ChatResponse;
import com.portfolio.rag.dto.ChatSessionDto;
import com.portfolio.rag.security.SecurityUtils;
import com.portfolio.rag.service.ChatMemoryService;
import com.portfolio.rag.service.RagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * RAG chat endpoints with persistent conversation memory.
 */
@Validated
@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "Grounded question answering with citations")
public class ChatController {

    private static final String SESSION_PATTERN = "^[A-Za-z0-9_-]{1,64}$";

    private final RagService ragService;
    private final ChatMemoryService chatMemoryService;

    /**
     * @param request session id and question
     * @return answer with citations
     */
    @PostMapping
    @Operation(summary = "Ask a question about the uploaded documents")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return ragService.chat(request);
    }

    /**
     * @param limit max sessions
     * @return current user's sessions
     */
    @GetMapping("/sessions")
    @Operation(summary = "List the current user's conversations")
    public List<ChatSessionDto> sessions(@RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return chatMemoryService.listSessions(SecurityUtils.currentUsername(), limit);
    }

    /**
     * @param sessionId session id
     * @return conversation history
     */
    @GetMapping("/history/{sessionId}")
    @Operation(summary = "Get conversation history")
    public List<ChatHistoryDto> history(@PathVariable @Pattern(regexp = SESSION_PATTERN) String sessionId) {
        return chatMemoryService.getHistory(sessionId, SecurityUtils.currentUsername());
    }

    /**
     * @param sessionId session id
     * @return 204
     */
    @DeleteMapping("/history/{sessionId}")
    @Operation(summary = "Delete a conversation")
    public ResponseEntity<Void> clear(@PathVariable @Pattern(regexp = SESSION_PATTERN) String sessionId) {
        chatMemoryService.clearSession(sessionId, SecurityUtils.currentUsername());
        return ResponseEntity.noContent().build();
    }
}
