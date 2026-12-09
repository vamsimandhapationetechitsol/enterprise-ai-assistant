package com.banking.ai.document.service;

import com.banking.ai.document.dto.DocumentRequest;
import com.banking.ai.document.dto.DocumentCategorySummary;
import com.banking.ai.document.dto.DocumentOwnerSummary;
import com.banking.ai.document.dto.DocumentTypeSummary;
import com.banking.ai.document.dto.DocumentTagSummary;
import com.banking.ai.document.dto.DocumentTagLifecycleSummary;
import com.banking.ai.document.dto.DocumentPageResponse;
import com.banking.ai.document.dto.DocumentResponse;
import com.banking.ai.document.dto.DocumentSearchRequest;
import com.banking.ai.document.dto.DocumentSortField;
import com.banking.ai.document.dto.DocumentStatusSummary;
import com.banking.ai.document.entity.DocumentMetadata;

import java.util.List;

public interface DocumentService {

    DocumentResponse createDocument(DocumentRequest request);

    List<DocumentResponse> getDocuments(DocumentMetadata.Status status, String category);

    List<DocumentResponse> getActiveDocuments();

    List<DocumentCategorySummary> getActiveCategorySummary();

    List<DocumentCategorySummary> getArchivedCategorySummary();

    List<DocumentOwnerSummary> getActiveOwnerSummary();

    List<DocumentOwnerSummary> getArchivedOwnerSummary();

    List<DocumentTypeSummary> getActiveTypeSummary();

    List<DocumentTypeSummary> getArchivedTypeSummary();

    List<DocumentTagSummary> getActiveTagSummary();

    List<DocumentTagSummary> getArchivedTagSummary();

    List<DocumentTagLifecycleSummary> getTagLifecycleSummary();

    List<DocumentResponse> getRecentlyUpdatedDocuments(int limit);

    List<DocumentResponse> getRecentlyArchivedDocuments(int limit);

    List<DocumentResponse> getDocumentsByTag(String tag);

    List<DocumentResponse> getDocumentsByOwner(String ownerEmail);

    List<DocumentResponse> getDocumentsByType(String documentType);

    DocumentPageResponse getDocumentsPage(
            DocumentMetadata.Status status, String category, int page, int size,
            DocumentSortField sortBy, boolean descending);

    DocumentResponse getDocument(Long id);

    DocumentResponse updateDocument(Long id, DocumentRequest request);

    void deleteDocument(Long id);

    DocumentResponse restoreDocument(Long id);

    List<DocumentResponse> searchDocuments(DocumentSearchRequest request);

    DocumentStatusSummary getStatusSummary();
}
