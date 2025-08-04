package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.SqlOrderBy;

import java.util.List;

public class SqlOrderByResolver extends SqlResolver {
    private SqlOrderBy orderBy;
    public SqlOrderByResolver(SqlOrderBy node) {
        this.orderBy = node;
    }
    @Override
    public List<AnalyTable> getTables() {
        SqlResolver resolver = SqlResolverFactory.createSqlResolver(orderBy.query);
        tables.addAll(resolver.getTables());
        return tables;
    }

    @Override
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        return getTables();
    }
}
