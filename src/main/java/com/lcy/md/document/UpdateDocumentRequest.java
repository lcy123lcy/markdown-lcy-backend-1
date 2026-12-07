package com.lcy.md.document;

/** 部分更新请求：字段为 {@code null} 表示不修改该字段。 */
public record UpdateDocumentRequest(String title, String content) {
}