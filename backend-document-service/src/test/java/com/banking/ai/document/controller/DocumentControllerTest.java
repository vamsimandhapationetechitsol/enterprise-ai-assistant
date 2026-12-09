package com.banking.ai.document.controller;

import com.banking.ai.document.dto.DocumentResponse;
import com.banking.ai.document.dto.DocumentCategorySummary;
import com.banking.ai.document.dto.DocumentOwnerSummary;
import com.banking.ai.document.dto.DocumentTypeSummary;
import com.banking.ai.document.dto.DocumentTagSummary;
import com.banking.ai.document.dto.DocumentTagLifecycleSummary;
import com.banking.ai.document.dto.DocumentPageResponse;
import com.banking.ai.document.dto.DocumentStatusSummary;
import com.banking.ai.document.dto.DocumentSortField;
import com.banking.ai.document.entity.DocumentMetadata;
import com.banking.ai.document.exception.GlobalExceptionHandler;
import com.banking.ai.document.service.DocumentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class DocumentControllerTest {

    @Mock DocumentService documentService;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new DocumentController(documentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void createDocumentReturnsCreatedMetadata() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L,
                "Quarterly Report",
                "PDF",
                "financial",
                "manager@bankingai.local",
                "Quarterly financial performance summary",
                List.of("quarterly", "finance"),
                DocumentMetadata.Status.INDEXED,
                null,
                null
        );
        when(documentService.createDocument(any())).thenReturn(response);

        String request = objectMapper.writeValueAsString(new DocumentPayload(
                "Quarterly Report",
                "PDF",
                "financial",
                "manager@bankingai.local",
                "Quarterly financial performance summary",
                List.of("quarterly", "finance")
        ));

        mockMvc.perform(post("/api/documents").contentType(MediaType.APPLICATION_JSON).content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Quarterly Report"))
                .andExpect(jsonPath("$.status").value("INDEXED"));
    }

    @Test
    void restoreDocumentReturnsIndexedMetadata() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L, "Quarterly Report", "PDF", "financial", "manager@bankingai.local",
                "Quarterly financial performance summary", List.of("quarterly"),
                DocumentMetadata.Status.INDEXED, null, null);
        when(documentService.restoreDocument(1L)).thenReturn(response);

        mockMvc.perform(put("/api/documents/1/restore"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("INDEXED"));
    }

    @Test
    void statusSummaryReturnsLifecycleCounts() throws Exception {
        when(documentService.getStatusSummary()).thenReturn(new DocumentStatusSummary(2, 8, 1));

        mockMvc.perform(get("/api/documents/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uploaded").value(2))
                .andExpect(jsonPath("$.indexed").value(8))
                .andExpect(jsonPath("$.archived").value(1));
    }

    @Test
    void pageEndpointReturnsPaginationMetadata() throws Exception {
        when(documentService.getDocumentsPage(null, null, 0, 20, DocumentSortField.TITLE, false))
                .thenReturn(new DocumentPageResponse(List.of(), 0, 20, 0, 0));

        mockMvc.perform(get("/api/documents/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20));
    }

    @Test
    void activeEndpointReturnsNonArchivedDocuments() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L, "Active Policy", "PDF", "policy", "manager@bankingai.local",
                "Current policy", List.of("policy"), DocumentMetadata.Status.INDEXED, null, null);
        when(documentService.getActiveDocuments()).thenReturn(List.of(response));

        mockMvc.perform(get("/api/documents/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("INDEXED"));
    }

    @Test
    void activeCategorySummaryReturnsCategoryCounts() throws Exception {
        when(documentService.getActiveCategorySummary()).thenReturn(List.of(new DocumentCategorySummary("risk", 2L)));

        mockMvc.perform(get("/api/documents/active/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("risk"))
                .andExpect(jsonPath("$[0].documentCount").value(2));
    }

    @Test
    void archivedCategorySummaryReturnsCategoryCounts() throws Exception {
        when(documentService.getArchivedCategorySummary()).thenReturn(List.of(new DocumentCategorySummary("risk", 2L)));

        mockMvc.perform(get("/api/documents/archived/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("risk"))
                .andExpect(jsonPath("$[0].documentCount").value(2));
    }

    @Test
    void archivedOwnerSummaryReturnsOwnerCounts() throws Exception {
        when(documentService.getArchivedOwnerSummary()).thenReturn(List.of(new DocumentOwnerSummary("manager@bankingai.local", 2L)));
        mockMvc.perform(get("/api/documents/archived/owners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ownerEmail").value("manager@bankingai.local"))
                .andExpect(jsonPath("$[0].documentCount").value(2));
    }

    @Test
    void archivedTypeSummaryReturnsTypeCounts() throws Exception {
        when(documentService.getArchivedTypeSummary()).thenReturn(List.of(new DocumentTypeSummary("PDF", 2L)));
        mockMvc.perform(get("/api/documents/archived/types"))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].documentType").value("PDF"))
                .andExpect(jsonPath("$[0].documentCount").value(2));
    }

    @Test
    void activeOwnerSummaryReturnsOwnerCounts() throws Exception {
        when(documentService.getActiveOwnerSummary()).thenReturn(List.of(new DocumentOwnerSummary("manager@bankingai.local", 2L)));

        mockMvc.perform(get("/api/documents/active/owners"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ownerEmail").value("manager@bankingai.local"))
                .andExpect(jsonPath("$[0].documentCount").value(2));
    }

    @Test
    void activeTypeSummaryReturnsTypeCounts() throws Exception {
        when(documentService.getActiveTypeSummary()).thenReturn(List.of(new DocumentTypeSummary("PDF", 2L)));

        mockMvc.perform(get("/api/documents/active/types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentType").value("PDF"))
                .andExpect(jsonPath("$[0].documentCount").value(2));
    }

    @Test
    void archivedTagSummaryReturnsTagCounts() throws Exception {
        when(documentService.getArchivedTagSummary()).thenReturn(List.of(new DocumentTagSummary("retention", 2L)));

        mockMvc.perform(get("/api/documents/archived/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tag").value("retention"))
                .andExpect(jsonPath("$[0].count").value(2));
    }

    @Test
    void tagLifecycleSummaryReturnsActiveAndArchivedCounts() throws Exception {
        when(documentService.getTagLifecycleSummary()).thenReturn(List.of(new DocumentTagLifecycleSummary("risk", 3L, 1L)));

        mockMvc.perform(get("/api/documents/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tag").value("risk"))
                .andExpect(jsonPath("$[0].activeCount").value(3))
                .andExpect(jsonPath("$[0].archivedCount").value(1));
    }

    @Test
    void recentEndpointReturnsTheRequestedNumberOfDocuments() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L, "New Policy", "PDF", "policy", "manager@bankingai.local",
                "Recently updated", List.of("policy"), DocumentMetadata.Status.INDEXED, null, null);
        when(documentService.getRecentlyUpdatedDocuments(1)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/documents/recent").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("New Policy"));
    }

    @Test
    void archivedRecentEndpointReturnsArchivedDocuments() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L, "Archived Policy", "PDF", "policy", "manager@bankingai.local",
                "Archived content", List.of("policy"), DocumentMetadata.Status.ARCHIVED, null, null);
        when(documentService.getRecentlyArchivedDocuments(1)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/documents/archived/recent").param("limit", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ARCHIVED"));
    }

    @Test
    void tagEndpointReturnsMatchingDocuments() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L, "Risk Assessment", "PDF", "risk", "manager@bankingai.local",
                "Risk review", List.of("compliance"), DocumentMetadata.Status.INDEXED, null, null);
        when(documentService.getDocumentsByTag("compliance")).thenReturn(List.of(response));

        mockMvc.perform(get("/api/documents/tag/compliance"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Risk Assessment"));
    }

    @Test
    void ownerEndpointReturnsMatchingDocuments() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L, "Credit Review", "PDF", "risk", "manager@bankingai.local",
                "Credit risk review", List.of("risk"), DocumentMetadata.Status.INDEXED, null, null);
        when(documentService.getDocumentsByOwner("manager@bankingai.local")).thenReturn(List.of(response));

        mockMvc.perform(get("/api/documents/owner/manager@bankingai.local"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ownerEmail").value("manager@bankingai.local"));
    }

    @Test
    void typeEndpointReturnsMatchingDocuments() throws Exception {
        DocumentResponse response = new DocumentResponse(
                1L, "Loan Agreement", "PDF", "lending", "manager@bankingai.local",
                "Lending agreement", List.of("lending"), DocumentMetadata.Status.INDEXED, null, null);
        when(documentService.getDocumentsByType("PDF")).thenReturn(List.of(response));

        mockMvc.perform(get("/api/documents/type/PDF"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentType").value("PDF"));
    }

    private record DocumentPayload(
            String title,
            String documentType,
            String category,
            String ownerEmail,
            String summary,
            List<String> tags
    ) {
    }
}
