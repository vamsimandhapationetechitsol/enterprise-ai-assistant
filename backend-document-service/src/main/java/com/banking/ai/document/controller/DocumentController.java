package com.banking.ai.document.controller;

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
import com.banking.ai.document.service.DocumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/documents")
@Tag(name = "Documents", description = "Document metadata CRUD and search APIs")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping
    @Operation(summary = "Create document metadata")
    public ResponseEntity<DocumentResponse> createDocument(@Valid @RequestBody DocumentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(documentService.createDocument(request));
    }

    @GetMapping
    @Operation(summary = "List document metadata, optionally filtered by status and category")
    public ResponseEntity<List<DocumentResponse>> getDocuments(
            @RequestParam(required = false) DocumentMetadata.Status status,
            @RequestParam(required = false) String category) {
        return ResponseEntity.ok(documentService.getDocuments(status, category));
    }

    @GetMapping("/active")
    @Operation(summary = "List active document metadata")
    public ResponseEntity<List<DocumentResponse>> getActiveDocuments() {
        return ResponseEntity.ok(documentService.getActiveDocuments());
    }

    @GetMapping("/active/categories")
    @Operation(summary = "Get active document counts by category")
    public ResponseEntity<List<DocumentCategorySummary>> getActiveCategorySummary() {
        return ResponseEntity.ok(documentService.getActiveCategorySummary());
    }

    @GetMapping("/archived/categories")
    @Operation(summary = "Get archived document counts by category")
    public ResponseEntity<List<DocumentCategorySummary>> getArchivedCategorySummary() {
        return ResponseEntity.ok(documentService.getArchivedCategorySummary());
    }

    @GetMapping("/active/owners")
    @Operation(summary = "Get active document counts by owner")
    public ResponseEntity<List<DocumentOwnerSummary>> getActiveOwnerSummary() {
        return ResponseEntity.ok(documentService.getActiveOwnerSummary());
    }

    @GetMapping("/archived/owners")
    @Operation(summary = "Get archived document counts by owner")
    public ResponseEntity<List<DocumentOwnerSummary>> getArchivedOwnerSummary() {
        return ResponseEntity.ok(documentService.getArchivedOwnerSummary());
    }

    @GetMapping("/active/types")
    @Operation(summary = "Get active document counts by document type")
    public ResponseEntity<List<DocumentTypeSummary>> getActiveTypeSummary() {
        return ResponseEntity.ok(documentService.getActiveTypeSummary());
    }

    @GetMapping("/archived/types")
    @Operation(summary = "Get archived document counts by document type")
    public ResponseEntity<List<DocumentTypeSummary>> getArchivedTypeSummary() {
        return ResponseEntity.ok(documentService.getArchivedTypeSummary());
    }

    @GetMapping("/active/tags")
    @Operation(summary = "Get active document counts by tag")
    public ResponseEntity<List<DocumentTagSummary>> getActiveTagSummary() {
        return ResponseEntity.ok(documentService.getActiveTagSummary());
    }

    @GetMapping("/archived/tags")
    @Operation(summary = "Get archived document counts by tag")
    public ResponseEntity<List<DocumentTagSummary>> getArchivedTagSummary() {
        return ResponseEntity.ok(documentService.getArchivedTagSummary());
    }

    @GetMapping("/tags")
    @Operation(summary = "Get document tag counts by lifecycle")
    public ResponseEntity<List<DocumentTagLifecycleSummary>> getTagLifecycleSummary() {
        return ResponseEntity.ok(documentService.getTagLifecycleSummary());
    }

    @GetMapping("/recent")
    @Operation(summary = "List recently updated active document metadata")
    public ResponseEntity<List<DocumentResponse>> getRecentlyUpdatedDocuments(
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        return ResponseEntity.ok(documentService.getRecentlyUpdatedDocuments(limit));
    }

    @GetMapping("/archived/recent")
    @Operation(summary = "List recently archived document metadata")
    public ResponseEntity<List<DocumentResponse>> getRecentlyArchivedDocuments(
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        return ResponseEntity.ok(documentService.getRecentlyArchivedDocuments(limit));
    }

    @GetMapping("/tag/{tag}")
    @Operation(summary = "List document metadata by tag")
    public ResponseEntity<List<DocumentResponse>> getDocumentsByTag(@PathVariable String tag) {
        return ResponseEntity.ok(documentService.getDocumentsByTag(tag));
    }

    @GetMapping("/owner/{ownerEmail}")
    @Operation(summary = "List document metadata by owner email")
    public ResponseEntity<List<DocumentResponse>> getDocumentsByOwner(@PathVariable String ownerEmail) {
        return ResponseEntity.ok(documentService.getDocumentsByOwner(ownerEmail));
    }

    @GetMapping("/type/{documentType}")
    @Operation(summary = "List document metadata by document type")
    public ResponseEntity<List<DocumentResponse>> getDocumentsByType(@PathVariable String documentType) {
        return ResponseEntity.ok(documentService.getDocumentsByType(documentType));
    }

    @GetMapping("/page")
    @Operation(summary = "List document metadata in sorted pages with optional status and category filters")
    public ResponseEntity<DocumentPageResponse> getDocumentsPage(
            @RequestParam(required = false) DocumentMetadata.Status status,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "TITLE") DocumentSortField sortBy,
            @RequestParam(defaultValue = "false") boolean descending) {
        return ResponseEntity.ok(documentService.getDocumentsPage(status, category, page, size, sortBy, descending));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get document metadata by id")
    public ResponseEntity<DocumentResponse> getDocument(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.getDocument(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update document metadata")
    public ResponseEntity<DocumentResponse> updateDocument(
            @PathVariable Long id,
            @Valid @RequestBody DocumentRequest request) {
        return ResponseEntity.ok(documentService.updateDocument(id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Archive document metadata")
    public ResponseEntity<Void> deleteDocument(@PathVariable Long id) {
        documentService.deleteDocument(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/restore")
    @Operation(summary = "Restore an archived document")
    public ResponseEntity<DocumentResponse> restoreDocument(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.restoreDocument(id));
    }

    @PostMapping("/search")
    @Operation(summary = "Search document metadata")
    public ResponseEntity<List<DocumentResponse>> searchDocuments(@Valid @RequestBody DocumentSearchRequest request) {
        return ResponseEntity.ok(documentService.searchDocuments(request));
    }

    @GetMapping("/summary")
    @Operation(summary = "Get document counts by lifecycle status")
    public ResponseEntity<DocumentStatusSummary> getStatusSummary() {
        return ResponseEntity.ok(documentService.getStatusSummary());
    }
}
