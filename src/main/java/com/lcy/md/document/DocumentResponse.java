package com.lcy.md.document;

import com.lcy.md.common.Times;

/**
 * 文档响应体。时间字段输出 ISO-8601（`Z` 结尾），与 Prisma 序列化 {@code Date} 的结果同形。
 *
 * <p>比 Node 的列表响应多一个 {@code userId} 字段（超集，前端不依赖）；避免为此再拆两个 DTO。
 *
 * @param id        主键。Java 创建时为 UUID，Node（Prisma cuid）创建时为 cuid，均为 TEXT，可混用
 * @param title     标题；创建时未提供则为「未命名文档」
 * @param content   Markdown 正文；创建时未提供则为空字符串
 * @param userId    所属用户 id；前端不展示，用于双后端同库排查
 * @param createdAt 创建时间，UTC 的 ISO-8601（毫秒精度 + Z）
 * @param updatedAt 最后更新时间，同上；列表排序字段
 */
public record DocumentResponse(
        String id,
        String title,
        String content,
        String userId,
        String createdAt,
        String updatedAt) {

    /** 由数据库行转换为响应：只做字段映射 + 时间格式化，不在这里做权限判断。 */
    public static DocumentResponse from(DocumentRow row) {
        return new DocumentResponse(
                row.getId(),
                row.getTitle(),
                row.getContent(),
                row.getUserId(),
                Times.toIso(row.getCreatedAt()),
                Times.toIso(row.getUpdatedAt()));
    }
}