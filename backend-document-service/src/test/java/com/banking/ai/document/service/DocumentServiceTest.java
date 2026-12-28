package com.banking.ai.document.service;

import com.banking.ai.document.dto.DocumentRequest;
import com.banking.ai.document.dto.DocumentSearchRequest;
import com.banking.ai.document.dto.DocumentSortField;
import com.banking.ai.document.dto.DocumentTagLifecycleSummary;
import com.banking.ai.document.entity.DocumentMetadata;
import com.banking.ai.document.repository.DocumentRepository;
import com.banking.ai.document.service.impl.DocumentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock DocumentRepository documentRepository;

    @Test
    void createsDocumentMetadataWithNormalizedOwnerEmail() {
        DocumentService service = new DocumentServiceImpl(documentRepository);
        DocumentRequest request = new DocumentRequest(
                "Quarterly Report",
                "PDF",
                "financial",
                " Manager@BankingAI.Local ",
                "Quarterly financial performance summary",
                List.of("quarterly", "finance")
        );
        when(documentRepository.save(any(DocumentMetadata.class))).thenAnswer(invocation -> {
            DocumentMetadata document = invocation.getArgument(0);
            document.setId(1L);
            return document;
        });

        service.createDocument(request);

        ArgumentCaptor<DocumentMetadata> captor = ArgumentCaptor.forClass(DocumentMetadata.class);
        verify(documentRepository).save(captor.capture());
        assertThat(captor.getValue().getOwnerEmail()).isEqualTo("manager@bankingai.local");
        assertThat(captor.getValue().getStatus()).isEqualTo(DocumentMetadata.Status.INDEXED);
    }

    @Test
    void summarizesActiveDocumentTagsCaseInsensitively() {
        DocumentMetadata first = new DocumentMetadata();
        first.setStatus(DocumentMetadata.Status.INDEXED);
        first.setTags(List.of("Risk", "Policy"));
        DocumentMetadata second = new DocumentMetadata();
        second.setStatus(DocumentMetadata.Status.UPLOADED);
        second.setTags(List.of("risk", ""));
        when(documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));
        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getActiveTagSummary())
                .extracting(summary -> summary.tag() + ":" + summary.count())
                .containsExactly("policy:1", "risk:2");
    }

    @Test
    void summarizesArchivedDocumentTagsCaseInsensitively() {
        DocumentMetadata first = new DocumentMetadata();
        first.setStatus(DocumentMetadata.Status.ARCHIVED);
        first.setTags(List.of("Retention", "Risk"));
        DocumentMetadata second = new DocumentMetadata();
        second.setStatus(DocumentMetadata.Status.ARCHIVED);
        second.setTags(List.of(" retention ", ""));
        when(documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));
        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getArchivedTagSummary())
                .extracting(summary -> summary.tag() + ":" + summary.count())
                .containsExactly("retention:2", "risk:1");
    }

    @Test
    void countsEachNormalizedTagOncePerActiveDocument() {
        DocumentMetadata first = new DocumentMetadata();
        first.setTags(List.of(" Risk ", "RISK", " ", "policy"));
        DocumentMetadata second = new DocumentMetadata();
        second.setTags(List.of("risk"));
        when(documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED))
                .thenReturn(List.of(first, second));

        assertThat(new DocumentServiceImpl(documentRepository).getActiveTagSummary())
                .extracting(row -> row.tag() + ":" + row.count())
                .containsExactly("policy:1", "risk:2");
    }

    @Test
    void countsRepeatedArchivedTagsOnceAndIgnoresMissingValues() {
        DocumentMetadata archived = new DocumentMetadata();
        archived.setTags(Arrays.asList("Risk", null, "risk", "  "));
        when(documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED))
                .thenReturn(List.of(archived));

        assertThat(new DocumentServiceImpl(documentRepository).getArchivedTagSummary())
                .extracting(row -> row.tag() + ":" + row.count())
                .containsExactly("risk:1");
    }

    @Test
    void keepsDistinctDocumentCountsSeparateByStatus() {
        DocumentMetadata active = new DocumentMetadata();
        active.setStatus(DocumentMetadata.Status.UPLOADED);
        active.setTags(List.of("Risk", "risk"));
        DocumentMetadata archived = new DocumentMetadata();
        archived.setStatus(DocumentMetadata.Status.ARCHIVED);
        archived.setTags(List.of(" RISK ", "risk"));
        when(documentRepository.findAll()).thenReturn(List.of(active, archived));

        assertThat(new DocumentServiceImpl(documentRepository).getTagLifecycleSummary())
                .containsExactly(new DocumentTagLifecycleSummary("risk", 1, 1));
    }

    @Test
    void summarizesTagCountsAcrossDocumentLifecycles() {
        DocumentMetadata active = new DocumentMetadata();
        active.setStatus(DocumentMetadata.Status.INDEXED);
        active.setTags(List.of("Risk", "Policy"));
        DocumentMetadata archived = new DocumentMetadata();
        archived.setStatus(DocumentMetadata.Status.ARCHIVED);
        archived.setTags(List.of("risk", "Retention"));
        when(documentRepository.findAll()).thenReturn(List.of(active, archived));
        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getTagLifecycleSummary())
                .extracting(summary -> summary.tag() + ":" + summary.activeCount() + ":" + summary.archivedCount())
                .containsExactly("policy:1:0", "retention:0:1", "risk:1:1");
    }

    @Test
    void searchesDocumentsByKeyword() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L);
        document.setTitle("Loan Policy");
        document.setDocumentType("PDF");
        document.setCategory("policy");
        document.setOwnerEmail("manager@bankingai.local");
        document.setSummary("Loan eligibility policy");

        when(documentRepository.findByTitleContainingIgnoreCaseOrCategoryContainingIgnoreCaseOrSummaryContainingIgnoreCase(
                "loan", "loan", "loan")).thenReturn(List.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.searchDocuments(new DocumentSearchRequest("loan")))
                .hasSize(1)
                .first()
                .extracting("title", "category")
                .containsExactly("Loan Policy", "policy");
    }

    @Test
    void archivesDocumentInsteadOfDeletingMetadata() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L);
        document.setTitle("Archive Test");
        document.setDocumentType("PDF");
        document.setCategory("policy");
        document.setOwnerEmail("manager@bankingai.local");

        when(documentRepository.findById(1L)).thenReturn(Optional.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);
        service.deleteDocument(1L);

        assertThat(document.getStatus()).isEqualTo(DocumentMetadata.Status.ARCHIVED);
        verify(documentRepository).save(document);
    }

    @Test
    void restoresArchivedDocumentToIndexedStatus() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L);
        document.setStatus(DocumentMetadata.Status.ARCHIVED);
        when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
        when(documentRepository.save(document)).thenReturn(document);

        DocumentService service = new DocumentServiceImpl(documentRepository);
        service.restoreDocument(1L);

        assertThat(document.getStatus()).isEqualTo(DocumentMetadata.Status.INDEXED);
        verify(documentRepository).save(document);
    }

    @Test
    void filtersDocumentsByStatusWhenRequested() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L);
        document.setTitle("Archived Policy");
        document.setDocumentType("PDF");
        document.setCategory("policy");
        document.setOwnerEmail("manager@bankingai.local");
        document.setStatus(DocumentMetadata.Status.ARCHIVED);
        when(documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getDocuments(DocumentMetadata.Status.ARCHIVED, null))
                .singleElement()
                .extracting("status")
                .isEqualTo(DocumentMetadata.Status.ARCHIVED);
    }

    @Test
    void returnsDocumentsThatHaveNotBeenArchived() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L); document.setTitle("Active Policy"); document.setDocumentType("PDF");
        document.setCategory("policy"); document.setOwnerEmail("manager@bankingai.local");
        document.setStatus(DocumentMetadata.Status.INDEXED);
        when(documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getActiveDocuments())
                .singleElement()
                .extracting("status")
                .isEqualTo(DocumentMetadata.Status.INDEXED);
    }

    @Test
    void summarizesActiveDocumentsByNormalizedCategory() {
        DocumentMetadata first = new DocumentMetadata();
        first.setId(1L); first.setTitle("Risk Policy"); first.setDocumentType("PDF");
        first.setCategory("Risk"); first.setOwnerEmail("manager@bankingai.local");
        DocumentMetadata second = new DocumentMetadata();
        second.setId(2L); second.setTitle("Credit Policy"); second.setDocumentType("PDF");
        second.setCategory(" risk "); second.setOwnerEmail("manager@bankingai.local");
        when(documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getActiveCategorySummary())
                .singleElement()
                .extracting("category", "documentCount")
                .containsExactly("risk", 2L);
    }

    @Test
    void summarizesArchivedDocumentsByNormalizedCategory() {
        DocumentMetadata first = new DocumentMetadata();
        first.setId(1L); first.setTitle("Archived Risk Policy"); first.setDocumentType("PDF");
        first.setCategory("Risk"); first.setOwnerEmail("manager@bankingai.local");
        first.setStatus(DocumentMetadata.Status.ARCHIVED);
        DocumentMetadata second = new DocumentMetadata();
        second.setId(2L); second.setTitle("Archived Credit Policy"); second.setDocumentType("PDF");
        second.setCategory(" risk "); second.setOwnerEmail("manager@bankingai.local");
        second.setStatus(DocumentMetadata.Status.ARCHIVED);
        when(documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getArchivedCategorySummary())
                .singleElement()
                .extracting("category", "documentCount")
                .containsExactly("risk", 2L);
    }

    @Test
    void summarizesArchivedDocumentsByNormalizedOwnerEmail() {
        DocumentMetadata first = new DocumentMetadata();
        first.setId(1L); first.setTitle("Archived Risk Policy"); first.setDocumentType("PDF"); first.setCategory("risk"); first.setOwnerEmail("Manager@BankingAI.Local"); first.setStatus(DocumentMetadata.Status.ARCHIVED);
        DocumentMetadata second = new DocumentMetadata();
        second.setId(2L); second.setTitle("Archived Credit Policy"); second.setDocumentType("PDF"); second.setCategory("risk"); second.setOwnerEmail(" manager@bankingai.local "); second.setStatus(DocumentMetadata.Status.ARCHIVED);
        when(documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));
        DocumentService service = new DocumentServiceImpl(documentRepository);
        assertThat(service.getArchivedOwnerSummary()).singleElement().extracting("ownerEmail", "documentCount").containsExactly("manager@bankingai.local", 2L);
    }

    @Test
    void summarizesActiveDocumentsByNormalizedOwnerEmail() {
        DocumentMetadata first = new DocumentMetadata();
        first.setId(1L); first.setTitle("Risk Policy"); first.setDocumentType("PDF");
        first.setCategory("risk"); first.setOwnerEmail("Manager@BankingAI.Local");
        DocumentMetadata second = new DocumentMetadata();
        second.setId(2L); second.setTitle("Credit Policy"); second.setDocumentType("PDF");
        second.setCategory("risk"); second.setOwnerEmail(" manager@bankingai.local ");
        when(documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getActiveOwnerSummary())
                .singleElement()
                .extracting("ownerEmail", "documentCount")
                .containsExactly("manager@bankingai.local", 2L);
    }

    @Test
    void summarizesArchivedDocumentsByNormalizedDocumentType() {
        DocumentMetadata first = new DocumentMetadata(); first.setId(1L); first.setTitle("Archived Risk Policy"); first.setDocumentType("pdf"); first.setCategory("risk"); first.setOwnerEmail("manager@bankingai.local"); first.setStatus(DocumentMetadata.Status.ARCHIVED);
        DocumentMetadata second = new DocumentMetadata(); second.setId(2L); second.setTitle("Archived Credit Policy"); second.setDocumentType(" PDF "); second.setCategory("risk"); second.setOwnerEmail("manager@bankingai.local"); second.setStatus(DocumentMetadata.Status.ARCHIVED);
        when(documentRepository.findByStatus(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));
        assertThat(new DocumentServiceImpl(documentRepository).getArchivedTypeSummary()).singleElement().extracting("documentType", "documentCount").containsExactly("PDF", 2L);
    }

    @Test
    void summarizesActiveDocumentsByNormalizedDocumentType() {
        DocumentMetadata first = new DocumentMetadata();
        first.setId(1L); first.setTitle("Risk Policy"); first.setDocumentType("pdf");
        first.setCategory("risk"); first.setOwnerEmail("manager@bankingai.local");
        DocumentMetadata second = new DocumentMetadata();
        second.setId(2L); second.setTitle("Credit Policy"); second.setDocumentType(" PDF ");
        second.setCategory("risk"); second.setOwnerEmail("manager@bankingai.local");
        when(documentRepository.findByStatusNot(DocumentMetadata.Status.ARCHIVED)).thenReturn(List.of(first, second));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getActiveTypeSummary())
                .singleElement()
                .extracting("documentType", "documentCount")
                .containsExactly("PDF", 2L);
    }

    @Test
    void returnsTheRequestedNumberOfRecentlyUpdatedActiveDocuments() {
        DocumentMetadata newest = new DocumentMetadata();
        newest.setId(1L); newest.setTitle("New Policy"); newest.setDocumentType("PDF");
        newest.setCategory("policy"); newest.setOwnerEmail("manager@bankingai.local");
        newest.setUpdatedDate(LocalDateTime.of(2026, 10, 5, 10, 0));
        DocumentMetadata older = new DocumentMetadata();
        older.setId(2L); older.setTitle("Older Policy"); older.setDocumentType("PDF");
        older.setCategory("policy"); older.setOwnerEmail("manager@bankingai.local");
        older.setUpdatedDate(LocalDateTime.of(2026, 10, 4, 10, 0));
        when(documentRepository.findByStatusNotOrderByUpdatedDateDesc(DocumentMetadata.Status.ARCHIVED))
                .thenReturn(List.of(newest, older));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getRecentlyUpdatedDocuments(1))
                .singleElement()
                .extracting("title")
                .isEqualTo("New Policy");
    }

    @Test
    void returnsTheRequestedNumberOfRecentlyArchivedDocuments() {
        DocumentMetadata newest = new DocumentMetadata();
        newest.setId(1L); newest.setTitle("Archived Policy"); newest.setDocumentType("PDF");
        newest.setCategory("policy"); newest.setOwnerEmail("manager@bankingai.local");
        newest.setStatus(DocumentMetadata.Status.ARCHIVED);
        DocumentMetadata older = new DocumentMetadata();
        older.setId(2L); older.setTitle("Older Archived Policy"); older.setDocumentType("PDF");
        older.setCategory("policy"); older.setOwnerEmail("manager@bankingai.local");
        older.setStatus(DocumentMetadata.Status.ARCHIVED);
        when(documentRepository.findByStatusOrderByUpdatedDateDesc(DocumentMetadata.Status.ARCHIVED))
                .thenReturn(List.of(newest, older));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getRecentlyArchivedDocuments(1))
                .singleElement()
                .extracting("title", "status")
                .containsExactly("Archived Policy", DocumentMetadata.Status.ARCHIVED);
    }

    @Test
    void filtersDocumentsByCategoryWhenRequested() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L);
        document.setTitle("Financial Report");
        document.setDocumentType("PDF");
        document.setCategory("financial");
        document.setOwnerEmail("manager@bankingai.local");
        when(documentRepository.findByCategoryIgnoreCase("financial")).thenReturn(List.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getDocuments(null, " financial "))
                .singleElement()
                .extracting("category")
                .isEqualTo("financial");
    }

    @Test
    void largePageDoesNotWrapBackToTheFirstDocument() {
        when(documentRepository.findAll()).thenReturn(List.of(pageDocument(1L, "Policy")));
        DocumentService service = new DocumentServiceImpl(documentRepository);

        var result = service.getDocumentsPage(null, null, 1_073_741_824, 4,
                DocumentSortField.TITLE, false);

        assertThat(result.documents()).isEmpty();
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.totalPages()).isEqualTo(1);
    }

    @Test
    void equalTitlesKeepTheirPagesWhenRepositoryOrderChanges() {
        var first = pageDocument(1L, "Policy");
        var second = pageDocument(2L, "POLICY");
        when(documentRepository.findAll()).thenReturn(List.of(second, first), List.of(first, second));
        DocumentService service = new DocumentServiceImpl(documentRepository);

        var pageZero = service.getDocumentsPage(null, null, 0, 1, DocumentSortField.TITLE, false);
        var pageOne = service.getDocumentsPage(null, null, 1, 1, DocumentSortField.TITLE, false);

        assertThat(pageZero.documents()).extracting("id").containsExactly(1L);
        assertThat(pageOne.documents()).extracting("id").containsExactly(2L);
    }

    @Test
    void equalUpdateTimesUseAscendingIdsEvenForDescendingDates() {
        var first = pageDocument(1L, "A");
        var second = pageDocument(2L, "B");
        when(documentRepository.findAll()).thenReturn(List.of(second, first));
        DocumentService service = new DocumentServiceImpl(documentRepository);

        var result = service.getDocumentsPage(null, null, 0, 10, DocumentSortField.UPDATED_DATE, true);

        assertThat(result.documents()).extracting("id").containsExactly(1L, 2L);
    }

    private DocumentMetadata pageDocument(long id, String title) {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(id);
        document.setTitle(title);
        document.setUpdatedDate(LocalDateTime.of(2026, 12, 1, 9, 0));
        return document;
    }

    @Test
    void returnsARequestedDocumentPage() {
        DocumentMetadata first = new DocumentMetadata();
        first.setId(1L); first.setTitle("First"); first.setDocumentType("PDF"); first.setCategory("policy"); first.setOwnerEmail("manager@bankingai.local");
        DocumentMetadata second = new DocumentMetadata();
        second.setId(2L); second.setTitle("Second"); second.setDocumentType("PDF"); second.setCategory("policy"); second.setOwnerEmail("manager@bankingai.local");
        when(documentRepository.findAll()).thenReturn(List.of(first, second));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getDocumentsPage(null, null, 1, 1, DocumentSortField.TITLE, false))
                .extracting("page", "size", "totalElements", "totalPages")
                .containsExactly(1, 1, 2L, 2);
    }

    @Test
    void sortsDocumentPagesByTitleInDescendingOrder() {
        DocumentMetadata alpha = new DocumentMetadata();
        alpha.setId(1L); alpha.setTitle("Alpha"); alpha.setDocumentType("PDF"); alpha.setCategory("policy"); alpha.setOwnerEmail("manager@bankingai.local");
        DocumentMetadata zebra = new DocumentMetadata();
        zebra.setId(2L); zebra.setTitle("Zebra"); zebra.setDocumentType("PDF"); zebra.setCategory("policy"); zebra.setOwnerEmail("manager@bankingai.local");
        when(documentRepository.findAll()).thenReturn(List.of(alpha, zebra));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getDocumentsPage(null, null, 0, 20, DocumentSortField.TITLE, true).documents())
                .extracting("title")
                .containsExactly("Zebra", "Alpha");
    }

    @Test
    void filtersDocumentsByTagWhenRequested() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L); document.setTitle("Risk Assessment"); document.setDocumentType("PDF");
        document.setCategory("risk"); document.setOwnerEmail("manager@bankingai.local");
        document.setTags(List.of("compliance", "review"));
        when(documentRepository.findDistinctByTagsIgnoreCase("compliance")).thenReturn(List.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getDocumentsByTag(" compliance "))
                .singleElement()
                .extracting("title")
                .isEqualTo("Risk Assessment");
    }

    @Test
    void filtersDocumentsByOwnerWhenRequested() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L); document.setTitle("Credit Review"); document.setDocumentType("PDF");
        document.setCategory("risk"); document.setOwnerEmail("manager@bankingai.local");
        when(documentRepository.findByOwnerEmailIgnoreCase("manager@bankingai.local")).thenReturn(List.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getDocumentsByOwner(" Manager@BankingAI.Local "))
                .singleElement()
                .extracting("ownerEmail")
                .isEqualTo("manager@bankingai.local");
    }

    @Test
    void filtersDocumentsByTypeWhenRequested() {
        DocumentMetadata document = new DocumentMetadata();
        document.setId(1L); document.setTitle("Loan Agreement"); document.setDocumentType("PDF");
        document.setCategory("lending"); document.setOwnerEmail("manager@bankingai.local");
        when(documentRepository.findByDocumentTypeIgnoreCase("PDF")).thenReturn(List.of(document));

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getDocumentsByType(" PDF "))
                .singleElement()
                .extracting("documentType")
                .isEqualTo("PDF");
    }

    @Test
    void returnsDocumentCountsByStatus() {
        when(documentRepository.countByStatus(DocumentMetadata.Status.UPLOADED)).thenReturn(2L);
        when(documentRepository.countByStatus(DocumentMetadata.Status.INDEXED)).thenReturn(8L);
        when(documentRepository.countByStatus(DocumentMetadata.Status.ARCHIVED)).thenReturn(1L);

        DocumentService service = new DocumentServiceImpl(documentRepository);

        assertThat(service.getStatusSummary())
                .extracting("uploaded", "indexed", "archived")
                .containsExactly(2L, 8L, 1L);
    }
}
