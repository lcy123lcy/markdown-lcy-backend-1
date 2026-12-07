package com.lcy.md.document;

/**
 * 创建文档请求。两个字段都可缺省：{@code title} 缺省为「未命名文档」，{@code content} 缺省为空串，
 * 与 Node 的 {@code body.title ?? '未命名文档'} 一致。
 */
public record CreateDocumentRequest(String title, String content) {
}