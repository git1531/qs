package com.techstar.ai.iqs.sql;

import org.springframework.stereotype.Service;


@Service
public class SqlAdjuster {
    public static String adjustSql(String sql) {
        //清除top语句
        sql = sql.replaceAll("(?<!\")\\b(?i)(top\\s+\\d+)\\b(?!\")", "");
        //清除limit语句
        sql = sql.replaceAll("(?<!\")\\b(?i)(limit\\s+\\d+)\\b(?!\")", "");
        //关键字加双引号
        sql = sql.replaceAll("(?<!\")\\b(?i)(current|time|power|minute|datetime|current_time|day|value|one|no|yes|max|min|avg|upper|lower|count|convert)\\b(?!\")", "\"$1\"");
        // 数字开头的命名加双引号
//        sql = sql.replaceAll("(?<!\")\\b(\\d*\\D*\\w*)\\b(?!\")", "\"$1\"");
        return sql;
    }
}
