package com.techstar.ai.iqs.sql;

import com.techstar.ai.iqs.sql.entity.AnalyField;
import com.techstar.ai.iqs.sql.entity.AnalyTable;
import com.techstar.ai.iqs.sql.resolver.SqlResolver;
import com.techstar.ai.iqs.sql.resolver.SqlResolverFactory;
import lombok.extern.slf4j.Slf4j;
import org.apache.calcite.sql.SqlNode;
import org.apache.calcite.sql.parser.SqlParser;
import org.apache.calcite.sql.validate.SqlConformanceEnum;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
public class AnalyzeSqlLineage {
    private String sql;
    private List<AnalyTable> tables;
    private SqlResolver resolver;
    private Map<String, AnalyTable> physicalTables = new HashMap<>();



    public AnalyzeSqlLineage(String text) throws Exception {
        sql = SqlAdjuster.adjustSql(text);
        log.info("处理后语句: " + sql);
        try {
            SqlParser.Config config = SqlParser.config()
                    .withCaseSensitive(false)  // 不区分大小写
                    .withConformance(SqlConformanceEnum.BABEL);
            SqlParser parser = SqlParser.create(sql, config);
            SqlNode sqlNode = parser.parseQuery();
            resolver = SqlResolverFactory.createSqlResolver(sqlNode);
            tables = resolver.getTables(true);
            AnalyTable ti = tables.get(0);
            buildPhysicalTables(ti, physicalTables);
        } catch (Exception e) {
            log.error("解析SQL语句失败: " + text);
            throw e;
        }
    }


    private AnalyTable cloneTable(AnalyTable table) {
        AnalyTable t = new AnalyTable();
        t.setAlias(table.getAlias());
        t.setName(table.getName());
        t.setSchema(table.getSchema());
        t.setType(table.getType());
        t.setJoinType(table.getJoinType());
        t.setFields(new ArrayList<>(table.getFields()));
        return t;
    }


    private void buildPhysicalTables(AnalyTable table, Map<String, AnalyTable> map) {
        if (table.getSubTables().size() == 0 && table.getIsRealTable()) {
            if (map.containsKey(table.getUniqueKey())) {
                AnalyTable t = map.get(table.getUniqueKey());
                List<AnalyField> list = Stream.concat(t.getFields().stream(), table.getFields().stream()).distinct().collect(Collectors.toList());
                t.setFields(list);
            } else {
                map.put(table.getUniqueKey(), cloneTable(table));
            }
        }

        for (AnalyTable subTable : table.getSubTables()) {
            buildPhysicalTables(subTable, map);
        }

        for (AnalyTable subTable : table.getWhereTables()) {
            buildPhysicalTables(subTable, map);
        }

        if (table.getFields().size() > 0) {
            for (AnalyField field : table.getFields()) {
                if (field.getSubTables().size() > 0) {
                    for (AnalyTable subTable : field.getSubTables()) {
                        buildPhysicalTables(subTable, map);
                    }
                }
            }
        }
    }

    public List<AnalyTable> getPhysicalTables() {
        return new ArrayList<>(physicalTables.values());
    }
}
