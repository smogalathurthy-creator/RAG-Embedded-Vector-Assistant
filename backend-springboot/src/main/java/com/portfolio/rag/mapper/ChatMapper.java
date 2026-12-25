package com.portfolio.rag.mapper;

import com.portfolio.rag.dto.ChatHistoryDto;
import com.portfolio.rag.model.ChatHistoryEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/** Maps chat history entities to DTOs. */
@Component
@RequiredArgsConstructor
public class ChatMapper {

    private final ChunkMapper chunkMapper;

    /**
     * @param entity chat turn
     * @return API representation
     */
    public ChatHistoryDto toDto(ChatHistoryEntity entity) {
        return new ChatHistoryDto(entity.getId(), entity.getSessionId(), entity.getQuestion(), entity.getAnswer(),
                entity.getCitations() == null ? List.of()
                        : entity.getCitations().stream().map(chunkMapper::toDto).toList(),
                entity.getTimestamp(), entity.getResponseTimeMs());
    }
}
