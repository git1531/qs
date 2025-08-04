package com.techstar.ai.iqs.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.techstar.ai.iqs.domain.entity.IqsDbInfo;
import com.techstar.ai.iqs.mapper.IqsDbInfoMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.sql.*;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
public class TableFetcherService {

    private DataSource dataSource;

    private final Map<String, String> dbTypeMap = new HashMap<>();

    private static Map<Long,DataSource> dataSourceMap = new HashMap<>();

    private static Map<Long,String> dataSourceContentMap = new HashMap<>();

    public void setDataSource(IqsDbInfo iqsDbInfo) {
        if (iqsDbInfo == null || iqsDbInfo.getId() == null) {
            throw new IllegalArgumentException("iqsDbInfo和id不能为空");
        }
        DataSource resultSource = dataSourceMap.get(iqsDbInfo.getId());
        if (resultSource == null || isChange(iqsDbInfo)) {
            synchronized (this) {
                resultSource = dataSourceMap.get(iqsDbInfo.getId());
                if (resultSource == null) {
                    try {
                        DataSource newDataSource = getDataSource(iqsDbInfo);
                        dataSourceMap.put(iqsDbInfo.getId(), newDataSource);
                        dataSourceContentMap.put(iqsDbInfo.getId(),iqsDbInfo.md5());
                        dataSource = newDataSource;
                    } catch (Exception e) {
                        throw new RuntimeException("Failed to create DataSource", e);
                    }
                } else {
                    dataSource = resultSource;
                }
            }
        } else {
            dataSource = resultSource;
        }
    }

    public boolean isChange(IqsDbInfo iqsDbInfo) {
        String sourceMd5 = dataSourceContentMap.get(iqsDbInfo.getId());
        if (sourceMd5 == null) {
            return true;
        }
        return !sourceMd5.equals(iqsDbInfo.md5());
    }


    public TableFetcherService(IqsDbInfoMapper iqsDbInfoMapper){
        // 初始化数据库类型与系统表查询SQL的映射 - 支持多个表查询
        dbTypeMap.put("MySQL", "SELECT TABLE_NAME, TABLE_ROWS FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA = ? AND TABLE_NAME IN ");
        dbTypeMap.put("DM", "SELECT TABLE_NAME, NUM_ROWS FROM ALL_TABLES WHERE OWNER = ? AND TABLE_NAME IN ");
        dbTypeMap.put("KingBase", "SELECT C.RELNAME, C.RELTUPLES FROM PG_CLASS C JOIN PG_NAMESPACE N ON (C.RELNAMESPACE = N.OID) " +
                "WHERE N.NSPNAME = ? AND C.RELNAME IN ");
       List<IqsDbInfo> iqsDbInfoList = iqsDbInfoMapper.selectList(new QueryWrapper<>());
       for(IqsDbInfo iqsDbInfo:iqsDbInfoList){
           DataSource dataSource = getDataSource(iqsDbInfo);
           if(dataSource != null){
               dataSourceContentMap.put(iqsDbInfo.getId(),iqsDbInfo.md5());
               dataSourceMap.put(iqsDbInfo.getId(),dataSource);
           }
       }
    }

    // 新增方法：获取多个表的行数
    public Map<String, Integer> getTableCounts(String schema, List<String> tableNames) {
        Map<String, Integer> result = new HashMap();
        String dbType = getDatabaseType();
        String baseSql = dbTypeMap.get(dbType);
        // 初始化结果集，默认所有表行数为0
        for (String tableName : tableNames) {
            result.put(tableName, 0);
        }
        if (baseSql == null) {
            // 不支持系统表查询，回退到逐个COUNT查询
            for (String tableName : tableNames) {
                result.put(tableName, getRowCountByCountQuery(schema, tableName));
            }
            return result;
        }
        // 构造包含所有表名的IN子句
        StringBuilder inClause = new StringBuilder();
        inClause.append("(");
        for (int i = 0; i < tableNames.size(); i++) {
            inClause.append("?");
            if (i < tableNames.size() - 1) {
                inClause.append(",");
            }
        }
        inClause.append(")");
        String sql = baseSql + inClause.toString();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            String schemaName = getCurrentSchema(conn);
            if (StringUtils.hasText(schemaName)) {
                schema = schemaName;
            }
            // 设置schema参数
            stmt.setString(1, schema);
            // 设置表名参数
            for (int i = 0; i < tableNames.size(); i++) {
                stmt.setString(i + 2, tableNames.get(i));
            }
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    String tableName = rs.getString(1);
                    int count = rs.getInt(2);
                    // 对于某些数据库，系统表数据可能不准确，需要验证
                    if (count > 0 || "MySQL".equals(dbType)) {
                        result.put(tableName, count);
                    } else {
                        // 回退到COUNT查询
                        result.put(tableName, getRowCountByCountQuery(schema, tableName));
                    }
                }
            }

            // 对于未能从系统表获取行数的表，回退到COUNT查询
            for (Map.Entry<String, Integer> entry : result.entrySet()) {
                if (entry.getValue() == -1) {
                    result.put(entry.getKey(), getRowCountByCountQuery(schema, entry.getKey()));
                }
            }

        } catch (SQLException e) {
            log.info("系统表查询失败，使用COUNT查询: {}", e.getMessage());
            // 系统表查询完全失败，回退到逐个COUNT查询
            for (String tableName : tableNames) {
                result.put(tableName, getRowCountByCountQuery(schema, tableName));
            }
        }
        return result;
    }

    // 保留原有方法以确保向后兼容
    public Integer getTableRowCount(String schema, String tableName) {
        Map<String, Integer> result = getTableCounts(schema, Arrays.asList(tableName));
        return result.getOrDefault(tableName, 0);
    }

    public static String getCurrentSchema(Connection connection) throws SQLException {
        // MySQL/PostgreSQL/KingBase 方式
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT DATABASE()")) {
            if (rs.next()) {
                return rs.getString(1);
            }
        } catch (SQLException e) {
            // 其他数据库方式
            try {
                return connection.getSchema();
            } catch (SQLException ex) {
                // 如果以上方法都不支持
                return connection.getCatalog(); // 有些数据库使用 catalog 代替 schema
            }
        }
        return null;
    }

    /**
     * 使用COUNT(*)查询表行数
     */
    private int getRowCountByCountQuery(String schema, String tableName) {
        String query = "SELECT COUNT(*) FROM " + (schema != null ? schema + "." : "") + tableName;

        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(query)) {

            if (rs.next()) {
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return -1;
    }

    /**
     * 获取数据库类型
     */
    private String getDatabaseType() {
        try (Connection conn = dataSource.getConnection()) {
            String dbName = conn.getMetaData().getDatabaseProductName();
            if (dbName.contains("MySQL")) {
                return "MySQL";
            } else if (dbName.contains("DM")) {
                return "DM";
            } else if (dbName.contains("Kingbase")) {
                return "KingBase";
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "Unknown";
    }

    private DataSource getDataSource(IqsDbInfo dbInfo) {
        try{
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl(dbInfo.getUrl());
            config.setUsername(dbInfo.getUsername());
            config.setPassword(dbInfo.getPassword());
            // 连接池配置
            config.setPoolName("MyHikariPool");
            config.setMaximumPoolSize(20);
            config.setMinimumIdle(5);
            config.setConnectionTimeout(10000); // 30秒
            config.setIdleTimeout(600000);     // 10分钟
            config.setMaxLifetime(1800000);    // 30分钟
            return new HikariDataSource(config);
        }catch (Exception e){
            log.error("获取数据源失败:{}",dbInfo.getId());
        }
        return null;
    }
}
