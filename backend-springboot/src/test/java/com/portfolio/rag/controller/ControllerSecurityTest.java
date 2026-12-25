package com.portfolio.rag.controller;

import com.portfolio.rag.dto.ChatResponse;
import com.portfolio.rag.dto.DocumentResponse;
import com.portfolio.rag.dto.TokenUsageDto;
import com.portfolio.rag.model.DocumentStatus;
import com.portfolio.rag.security.SecurityConfig;
import com.portfolio.rag.service.ChatMemoryService;
import com.portfolio.rag.service.DocumentService;
import com.portfolio.rag.service.RagService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.portfolio.rag.config.SecurityProperties;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ChatController.class, DocumentController.class})
@Import(SecurityConfig.class)
@EnableConfigurationProperties(SecurityProperties.class)
class ControllerSecurityTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RagService ragService;
    @MockitoBean
    private ChatMemoryService chatMemoryService;
    @MockitoBean
    private DocumentService documentService;

    private static final String CHAT_BODY = "{\"sessionId\":\"123\",\"question\":\"What are PTO policies?\"}";

    @Test
    void chatRequiresAuthentication() throws Exception {
        mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content(CHAT_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void chatReturnsAnswerWithCitations() throws Exception {
        when(ragService.chat(any())).thenReturn(new ChatResponse("Employees receive 15 PTO days annually.",
                List.of(new com.portfolio.rag.dto.CitationDto("HRPolicy.pdf", 12, "d1", "c1", "snippet", 0.9)),
                "123", 100, TokenUsageDto.empty(), true));

        mvc.perform(post("/api/chat").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(CHAT_BODY))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(jsonPath("$.answer").value("Employees receive 15 PTO days annually."))
                .andExpect(jsonPath("$.citations[0].document").value("HRPolicy.pdf"))
                .andExpect(jsonPath("$.citations[0].page").value(12));
    }

    @Test
    void chatValidatesRequest() throws Exception {
        mvc.perform(post("/api/chat").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"sessionId\":\"bad id!\",\"question\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.question").exists())
                .andExpect(jsonPath("$.errors.sessionId").exists());
    }

    @Test
    void uploadRequiresAdminRole() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());
        mvc.perform(multipart("/api/documents/upload").file(file)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanUpload() throws Exception {
        when(documentService.upload(any())).thenReturn(new DocumentResponse("d1", "a.txt", Instant.now(), "admin",
                "text/plain", 1, DocumentStatus.READY, 1, 1, null));
        MockMultipartFile file = new MockMultipartFile("file", "a.txt", "text/plain", "x".getBytes());
        mvc.perform(multipart("/api/documents/upload").file(file)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY"));
    }

    @Test
    void userCannotDelete() throws Exception {
        mvc.perform(delete("/api/documents/d1").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }
}
