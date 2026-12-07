package com.lcy.md.auth;

import java.time.LocalDateTime;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RefreshTokenMapper {

    @Insert("""
            INSERT INTO "RefreshToken" ("id", "userId", "token", "expiresAt", "createdAt")
            VALUES (#{id}, #{userId}, #{token}, #{expiresAt}, #{createdAt})
            """)
    int insert(RefreshTokenRow row);

    @Select("""
            SELECT rt."id", rt."userId", rt."token", rt."expiresAt", rt."createdAt",
                   u."username" AS "username", u."role"::text AS "role"
            FROM "RefreshToken" rt
            JOIN "User" u ON u."id" = rt."userId"
            WHERE rt."token" = #{token}
            """)
    RefreshTokenRow findWithUserByToken(@Param("token") String token);

    @Delete("DELETE FROM \"RefreshToken\" WHERE \"id\" = #{id}")
    int deleteById(@Param("id") String id);

    @Delete("DELETE FROM \"RefreshToken\" WHERE \"token\" = #{token}")
    int deleteByToken(@Param("token") String token);

    @Delete("DELETE FROM \"RefreshToken\" WHERE \"expiresAt\" < #{before}")
    int deleteExpired(@Param("before") LocalDateTime before);
}