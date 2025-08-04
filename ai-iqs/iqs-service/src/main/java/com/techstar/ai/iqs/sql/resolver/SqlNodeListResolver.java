package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.SqlNode;
import org.apache.calcite.sql.SqlNodeList;

import java.util.List;

public class SqlNodeListResolver extends SqlResolver {
    private SqlNodeList nodeList;
    public SqlNodeListResolver(SqlNodeList node) {
        this.nodeList = node;
    }

    @Override
    public List<AnalyTable> getTables() {
        for (SqlNode node : nodeList) {
            SqlResolver resolver = SqlResolverFactory.createSqlResolver(node);
            tables.addAll(resolver.getTables());
        }
        return tables;
    }

    @Override
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        return getTables();
    }
}
