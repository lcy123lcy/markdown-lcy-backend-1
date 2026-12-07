package com.lcy.md.document;

import com.lcy.md.security.AuthPrincipal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * 文档 CRUD 端点。状态码与 NestJS 后端逐条对齐：
 *
 * <ul>
 *   <li>列表/详情/更新 → 200</li>
 *   <li>创建 → 201</li>
 *   <li>删除 → 204（无响应体）</li>
 * </ul>
 *
 * <p>控制器只做「取参数 + 转发」：鉴权身份由 {@code JwtAuthenticationFilter} 解析令牌后注入，
 * 权限判定与 404/403 语义全在 {@link DocumentService}，避免两处各判一次而产生分叉。
 */
@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    /** 列表：USER 只返回本人、ADMIN 返回全部，顺序由 mapper 的 {@code updatedAt DESC} 决定。 */
    @GetMapping
    public List<DocumentResponse> findAll(@AuthenticationPrincipal AuthPrincipal principal) {
        return documentService.findAll(principal);
    }

    /** 详情：不存在 → 404（message 里带 id），越权 → 403。 */
    @GetMapping("/{id}")
    public DocumentResponse findOne(
            @PathVariable String id,
            @AuthenticationPrincipal AuthPrincipal principal) {
        return documentService.findOne(id, principal);
    }

    /**
     * 创建：请求体可为空（{@code required = false}），
     * 缺省值（标题「未命名文档」、内容空串）由 service 统一填充，避免控制器里出现第二处默认值。
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse create(
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestBody(required = false) CreateDocumentRequest request) {
        // 空 body 时 request 为 null，这里转成 null 字段交给 service 走缺省逻辑
        String title = request == null ? null : request.title();
        String content = request == null ? null : request.content();
        return documentService.create(title, content, principal);
    }

    /** 部分更新：只写入提交了的字段，未提交的保持原值（null 即「不修改」）。 */
    @PutMapping("/{id}")
    public DocumentResponse update(
            @PathVariable String id,
            @AuthenticationPrincipal AuthPrincipal principal,
            @RequestBody(required = false) UpdateDocumentRequest request) {
        // 与创建一致：缺失字段一律传 null，由 mapper 的 &lt;set&gt; 跳过
        String title = request == null ? null : request.title();
        String content = request == null ? null : request.content();
        return documentService.update(id, principal, title, content);
    }

    /** 删除：先做可访问性判定（404/403），再删；成功返回 204。 */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable String id, @AuthenticationPrincipal AuthPrincipal principal) {
        documentService.remove(id, principal);
    }
}