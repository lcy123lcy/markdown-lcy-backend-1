package com.lcy.md.user;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * Prisma 生成的表名与列名大小写敏感，必须用双引号包裹；{@code role} 是 PG 枚举 {@code "Role"}。
 */
@Mapper
public interface UserMapper {

    String COLUMNS =
            "\"id\", \"username\", \"passwordHash\", \"role\"::text AS \"role\", \"createdAt\", \"updatedAt\"";

    @Select("SELECT " + COLUMNS + " FROM \"User\" WHERE \"username\" = #{username}")
    UserRow findByUsername(@Param("username") String username);

    @Select("SELECT " + COLUMNS + " FROM \"User\" WHERE \"id\" = #{id}")
    UserRow findById(@Param("id") String id);

    @Select("SELECT count(*) FROM \"User\" WHERE \"username\" = #{username}")
    int countByUsername(@Param("username") String username);

    @Insert("""
            INSERT INTO "User" ("id", "username", "passwordHash", "role", "createdAt", "updatedAt")
            VALUES (#{id}, #{username}, #{passwordHash}, CAST(#{role} AS "Role"), #{createdAt}, #{updatedAt})
            """)
    int insert(UserRow row);
}