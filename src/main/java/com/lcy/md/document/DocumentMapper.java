package com.lcy.md.document;

import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface DocumentMapper {

    String COLUMNS = "\"id\", \"title\", \"content\", \"userId\", \"createdAt\", \"updatedAt\"";

    @Select("SELECT " + COLUMNS + " FROM \"Document\" ORDER BY \"updatedAt\" DESC")
    List<DocumentRow> findAll();

    @Select("SELECT " + COLUMNS + " FROM \"Document\" WHERE \"userId\" = #{userId} ORDER BY \"updatedAt\" DESC")
    List<DocumentRow> findByUserId(@Param("userId") String userId);

    @Select("SELECT " + COLUMNS + " FROM \"Document\" WHERE \"id\" = #{id}")
    DocumentRow findById(@Param("id") String id);

    @Insert("""
            INSERT INTO "Document" ("id", "title", "content", "userId", "createdAt", "updatedAt")
            VALUES (#{id}, #{title}, #{content}, #{userId}, #{createdAt}, #{updatedAt})
            """)
    int insert(DocumentRow row);

    /**
     * 部分更新：只写入非 null 字段，并显式推进 {@code updatedAt}
     * （Prisma 的 {@code @updatedAt} 由客户端维护，数据库层没有触发器）。
     */
    @Update("""
            <script>
            UPDATE "Document"
            <set>
              <if test="title != null">"title" = #{title},</if>
              <if test="content != null">"content" = #{content},</if>
              "updatedAt" = #{updatedAt}
            </set>
            WHERE "id" = #{id}
            </script>
            """)
    int update(
            @Param("id") String id,
            @Param("title") String title,
            @Param("content") String content,
            @Param("updatedAt") LocalDateTime updatedAt);

    @Delete("DELETE FROM \"Document\" WHERE \"id\" = #{id}")
    int deleteById(@Param("id") String id);
}