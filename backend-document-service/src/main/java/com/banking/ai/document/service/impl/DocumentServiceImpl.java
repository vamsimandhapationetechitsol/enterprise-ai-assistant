package com.banking.ai.document.service.impl;

import com.banking.ai.document.dto.DocumentRequest;
import com.banking.ai.document.dto.DocumentCategorySummary;
import com.banking.ai.document.dto.DocumentOwnerSummary;
import com.banking.ai.document.dto.DocumentTypeSummary;
import com.banking.ai.document.dto.DocumentTagSummary;
import com.banking.ai.document.dto.DocumentTagLifecycleSummary;
import com.banking.ai.document.dto.DocumentPageResponse;
import com.banking.ai.document.dto.DocumentResponse;
import com.banking.ai.document.dto.DocumentSearchRequest;
import com.banking.ai.document.dto.DocumentStatusSummary;
import com.banking.ai.document.dto.DocumentSortField;
import com.banking.ai.document.entity.DocumentMetadata;
import com.banking.ai.document.exception.DocumentNotFoundException;
import com.banking.ai.document.mapper.DocumentMapper;
import com.banking.ai.document.repository.DocumentRepository;
import com.banking.ai.document.service.DocumentService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional
public class DocumentServiceImpl implements DocumentService {

    private final DocumentRepository documentRepository;

    public DocumentServiceImpl(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    @Override
    public DocumentResponse createDocument(DocumentRequest request) {
        DocumentMetadata document = DocumentMapper.toEntity(request);
        return DocumentMapper.toResponse(documentRepository.save(document));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> getDocuments(DocumentMetadata.Status status, String category) {
        String normalizedCategory = category == null || category.isBlank() ? null : category.trim();
        List<DocumentMetadata> documents;
        if (status != null && normalizedCategory != null) {
            documents = documentRepository.findByStatusAndCategoryIgnoreCase(status, normalizedCategory);
        } else if (status != null) {
            documents = documentRepository.findByStatus(status);
        } else if (normalizedCategory != null) {
            documents = documentRepository.findByCategoryIgnoreCase(normalizedCategory);
        } else {
            documents = documentRepository.findAll();
        }
        return documents
                .stream()
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> getActiveDocuments() {
        return documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentCategorySummary> getActiveCategorySummary() {
        return documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .collect(Collectors.groupingBy(
                        document -> document.getCategory().trim().toLowerCase(Locale.ROOT),
                        TreeMap::new,
                        Collectors.counting()))
                .entrySet()
                .stream()
                .map(entry -> new DocumentCategorySummary(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentCategorySummary> getArchivedCategorySummary() {
        return documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .collect(Collectors.groupingBy(
                        document -> document.getCategory().trim().toLowerCase(Locale.ROOT),
                        TreeMap::new,
                        Collectors.counting()))
                .entrySet()
                .stream()
                .map(entry -> new DocumentCategorySummary(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentOwnerSummary> getActiveOwnerSummary() {
        return documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .collect(Collectors.groupingBy(
                        document -> document.getOwnerEmail().trim().toLowerCase(Locale.ROOT),
                        TreeMap::new,
                        Collectors.counting()))
                .entrySet()
                .stream()
                .map(entry -> new DocumentOwnerSummary(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentOwnerSummary> getArchivedOwnerSummary() {
        return documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .collect(Collectors.groupingBy(document -> document.getOwnerEmail().trim().toLowerCase(Locale.ROOT), TreeMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new DocumentOwnerSummary(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentTypeSummary> getActiveTypeSummary() {
        return documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .collect(Collectors.groupingBy(
                        document -> document.getDocumentType().trim().toUpperCase(Locale.ROOT),
                        TreeMap::new,
                        Collectors.counting()))
                .entrySet()
                .stream()
                .map(entry -> new DocumentTypeSummary(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentTypeSummary> getArchivedTypeSummary() {
        return documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED).stream()
                .collect(Collectors.groupingBy(document -> document.getDocumentType().trim().toUpperCase(Locale.ROOT), TreeMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new DocumentTypeSummary(entry.getKey(), entry.getValue()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentTagSummary> getActiveTagSummary() {
        return summarizeTags(documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentTagSummary> getArchivedTagSummary() {
        return summarizeTags(documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentTagLifecycleSummary> getTagLifecycleSummary() {
        TreeMap<String, long[]> tagCounts = new TreeMap<>();
        documentRepository.findAll().forEach(document -> distinctTags(document)
                .forEach(tag -> {
                    long[] counts = tagCounts.computeIfAbsent(tag, ignored -> new long[2]);
                    if (document.getStatus() == DocumentMetadata.Status.ARCHIVED) {
                        counts[1]++;
                    } else {
                        counts[0]++;
                    }
                }));
        return tagCounts.entrySet().stream()
                .map(entry -> new DocumentTagLifecycleSummary(entry.getKey(), entry.getValue()[0], entry.getValue()[1]))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> getRecentlyUpdatedDocuments(int limit) {
        return documentRepository.findByStatusNotOrderByUpdatedDateDesc(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .limit(limit)
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> getRecentlyArchivedDocuments(int limit) {
        return documentRepository.findByStatusOrderByUpdatedDateDesc(DocumentMetadata.Status.ARCHIVED)
                .stream()
                .limit(limit)
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> getDocumentsByTag(String tag) {
        return documentRepository.findDistinctByTagsIgnoreCase(tag.trim())
                .stream()
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> getDocumentsByOwner(String ownerEmail) {
        return documentRepository.findByOwnerEmailIgnoreCase(ownerEmail.trim().toLowerCase(Locale.ROOT))
                .stream()
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> getDocumentsByType(String documentType) {
        return documentRepository.findByDocumentTypeIgnoreCase(documentType.trim())
                .stream()
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentPageResponse getDocumentsPage(
            DocumentMetadata.Status status, String category, int page, int size,
            DocumentSortField sortBy, boolean descending) {
        List<DocumentResponse> documents = getDocuments(status, category);
        Comparator<DocumentResponse> comparator = sortBy == DocumentSortField.UPDATED_DATE
                ? Comparator.comparing(DocumentResponse::updatedDate, Comparator.nullsLast(Comparator.naturalOrder()))
                : Comparator.comparing(DocumentResponse::title, String.CASE_INSENSITIVE_ORDER);
        if (descending) {
            comparator = comparator.reversed();
        }
        int totalElements = documents.size();
        int totalPages = (int) Math.ceil((double) totalElements / size);
        long offset = (long) page * size;
        if (offset >= totalElements) {
            return new DocumentPageResponse(List.of(), page, size, totalElements, totalPages);
        }
        documents = documents.stream()
                .sorted(comparator.thenComparing(DocumentResponse::id))
                .toList();
        int end = (int) Math.min(offset + size, totalElements);
        return new DocumentPageResponse(documents.subList((int) offset, end), page, size, totalElements, totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentResponse getDocument(Long id) {
        return DocumentMapper.toResponse(findEntity(id));
    }

    @Override
    public DocumentResponse updateDocument(Long id, DocumentRequest request) {
        DocumentMetadata document = findEntity(id);
        DocumentMapper.updateEntity(document, request);
        return DocumentMapper.toResponse(documentRepository.save(document));
    }

    @Override
    public void deleteDocument(Long id) {
        DocumentMetadata document = findEntity(id);
        document.setStatus(DocumentMetadata.Status.ARCHIVED);
        documentRepository.save(document);
    }

    @Override
    public DocumentResponse restoreDocument(Long id) {
        DocumentMetadata document = findEntity(id);
        document.setStatus(DocumentMetadata.Status.INDEXED);
        return DocumentMapper.toResponse(documentRepository.save(document));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DocumentResponse> searchDocuments(DocumentSearchRequest request) {
        String keyword = request.keyword().trim();
        return documentRepository
                .findByTitleContainingIgnoreCaseOrCategoryContainingIgnoreCaseOrSummaryContainingIgnoreCase(
                        keyword, keyword, keyword)
                .stream()
                .map(DocumentMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentStatusSummary getStatusSummary() {
        return new DocumentStatusSummary(
                documentRepository.countByStatus(DocumentMetadata.Status.UPLOADED),
                documentRepository.countByStatus(DocumentMetadata.Status.INDEXED),
                documentRepository.countByStatus(DocumentMetadata.Status.ARCHIVED));
    }

    private DocumentMetadata findEntity(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new DocumentNotFoundException("Document not found with id: " + id));
    }

    private Stream<String> distinctTags(DocumentMetadata document) {
        return document.getTags().stream()
                .filter(Objects::nonNull)
                .map(tag -> tag.strip().toLowerCase(Locale.ROOT))
                .filter(tag -> !tag.isBlank())
                .distinct();
    }

    private List<DocumentTagSummary> summarizeTags(List<DocumentMetadata> documents) {
        return documents.stream()
                .flatMap(this::distinctTags)
                .collect(Collectors.groupingBy(tag -> tag, TreeMap::new, Collectors.counting()))
                .entrySet().stream()
                .map(entry -> new DocumentTagSummary(entry.getKey(), entry.getValue()))
                .toList();
    }
}
