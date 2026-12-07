package com.lcy.md.document;

import com.lcy.md.common.ApiErrors;
import com.lcy.md.common.ApiException;
import com.lcy.md.common.Times;
import com.lcy.md.security.AuthPrincipal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * 文档用例。权限语义与 NestJS 的 {@code DocumentsService} 一致：
 * 先按 id 取行（不存在 404），再判断是否本人或 ADMIN（否则 403）。
 */
@Service
public class DocumentService {

    private final DocumentMapper documentMapper;

    public DocumentService(DocumentMapper documentMapper) {
        this.documentMapper = documentMapper;
    }

    public List<DocumentResponse> findAll(AuthPrincipal principal) {
        List<DocumentRow> rows = principal.isAdmin()
                ? documentMapper.findAll()
                : documentMapper.findByUserId(principal.id());
        return rows.stream().map(DocumentResponse::from).toList();
    }

    public DocumentResponse findOne(String id, AuthPrincipal principal) {
        return DocumentResponse.from(requireAccessible(id, principal));
    }

    public DocumentResponse create(String title, String content, AuthPrincipal principal) {
        LocalDateTime now = Times.nowUtc();
        DocumentRow row = new DocumentRow();
        row.setId(UUID.randomUUID().toString());
        row.setTitle(title == null ? ApiErrors.DEFAULT_DOCUMENT_TITLE : title);
        row.setContent(content == null ? "" : content);
        row.setUserId(principal.id());
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        documentMapper.insert(row);
        return DocumentResponse.from(row);
    }

    public DocumentResponse update(
            String id,
            AuthPrincipal principal,
            String title,
            String content) {
        requireAccessible(id, principal);
        documentMapper.update(id, title, content, Times.nowUtc());
        return DocumentResponse.from(documentMapper.findById(id));
    }

    public void remove(String id, AuthPrincipal principal) {
        requireAccessible(id, principal);
        documentMapper.deleteById(id);
    }

    private DocumentRow requireAccessible(String id, AuthPrincipal principal) {
        DocumentRow row = documentMapper.findById(id);
        if (row == null) {
            throw ApiException.notFound(ApiErrors.documentNotFound(id));
        }
        if (!principal.isAdmin() && !principal.id().equals(row.getUserId())) {
            throw ApiException.forbidden(ApiErrors.FORBIDDEN_DOCUMENT);
        }
        return row;
    }
}