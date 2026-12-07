package com.lcy.md.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.lcy.md.common.ApiErrors;
import com.lcy.md.common.ApiException;
import com.lcy.md.security.AuthPrincipal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    private static final AuthPrincipal ALICE = new AuthPrincipal("u1", "alice", "USER");
    private static final AuthPrincipal ADMIN = new AuthPrincipal("u9", "root", "ADMIN");

    @Mock
    private DocumentMapper documentMapper;

    private DocumentService documentService;

    @BeforeEach
    void setUp() {
        documentService = new DocumentService(documentMapper);
    }

    @Test
    void userListsOnlyOwnDocuments() {
        when(documentMapper.findByUserId("u1")).thenReturn(List.of(doc("d1", "u1")));

        List<DocumentResponse> documents = documentService.findAll(ALICE);

        assertThat(documents).hasSize(1);
        verify(documentMapper, never()).findAll();
    }

    @Test
    void adminListsAllDocuments() {
        when(documentMapper.findAll()).thenReturn(List.of(doc("d1", "u1"), doc("d2", "u2")));

        assertThat(documentService.findAll(ADMIN)).hasSize(2);
        verify(documentMapper, never()).findByUserId(any());
    }

    @Test
    void missingDocumentIs404() {
        when(documentMapper.findById("gone")).thenReturn(null);

        assertThatThrownBy(() -> documentService.findOne("gone", ALICE))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ex.getMessage()).contains("gone");
                });
    }

    @Test
    void foreignDocumentIs403() {
        when(documentMapper.findById("d2")).thenReturn(doc("d2", "u2"));

        assertThatThrownBy(() -> documentService.findOne("d2", ALICE))
                .isInstanceOfSatisfying(ApiException.class, ex -> {
                    assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(ex.getMessage()).isEqualTo(ApiErrors.FORBIDDEN_DOCUMENT);
                });
    }

    @Test
    void adminCanReadForeignDocument() {
        when(documentMapper.findById("d2")).thenReturn(doc("d2", "u2"));

        assertThat(documentService.findOne("d2", ADMIN).id()).isEqualTo("d2");
    }

    @Test
    void createFallsBackToDefaultTitleAndEmptyContent() {
        when(documentMapper.insert(any())).thenReturn(1);

        DocumentResponse created = documentService.create(null, null, ALICE);

        assertThat(created.title()).isEqualTo(ApiErrors.DEFAULT_DOCUMENT_TITLE);
        assertThat(created.content()).isEmpty();
        assertThat(created.userId()).isEqualTo("u1");
        verify(documentMapper).insert(argThat(row -> ApiErrors.DEFAULT_DOCUMENT_TITLE.equals(row.getTitle())));
    }

    @Test
    void updateOnlyWritesProvidedFields() {
        when(documentMapper.findById("d1")).thenReturn(doc("d1", "u1"));
        when(documentMapper.update(eq("d1"), eq(null), eq("new content"), any())).thenReturn(1);

        documentService.update("d1", ALICE, null, "new content");

        verify(documentMapper).update(eq("d1"), eq(null), eq("new content"), any(LocalDateTime.class));
    }

    @Test
    void updateRejectsForeignDocument() {
        when(documentMapper.findById("d2")).thenReturn(doc("d2", "u2"));

        assertThatThrownBy(() -> documentService.update("d2", ALICE, "hack", null))
                .isInstanceOf(ApiException.class);
        verify(documentMapper, never()).update(any(), any(), any(), any());
    }

    @Test
    void removeChecksAccessBeforeDeleting() {
        when(documentMapper.findById("d2")).thenReturn(doc("d2", "u2"));

        assertThatThrownBy(() -> documentService.remove("d2", ALICE))
                .isInstanceOf(ApiException.class);
        verify(documentMapper, never()).deleteById(any());
    }

    @Test
    void removeDeletesOwnDocument() {
        when(documentMapper.findById("d1")).thenReturn(doc("d1", "u1"));

        documentService.remove("d1", ALICE);

        verify(documentMapper).deleteById("d1");
    }

    private DocumentRow doc(String id, String userId) {
        LocalDateTime now = LocalDateTime.of(2026, 1, 2, 3, 4, 5, 600_000_000);
        DocumentRow row = new DocumentRow();
        row.setId(id);
        row.setTitle("标题 " + id);
        row.setContent("# 内容");
        row.setUserId(userId);
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        return row;
    }
}