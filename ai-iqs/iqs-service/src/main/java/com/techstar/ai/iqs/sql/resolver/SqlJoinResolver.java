package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.SqlJoin;

import java.util.List;

public class SqlJoinResolver extends SqlResolver {
    private SqlJoin join;
    public SqlJoinResolver(SqlJoin node) {
        this.join = node;
    }
    @Override
    public List<AnalyTable> getTables() {
        SqlResolver resolver = SqlResolverFactory.createSqlResolver(join.getLeft());
        List<AnalyTable> leftTables = resolver.getTables(true);
        if(leftTables.size() == 1) {
            leftTables.get(0).setType("main table");
        }
        resolver = SqlResolverFactory.createSqlResolver(join.getRight());
        List<AnalyTable> rightTables = resolver.getTables(true);
        if(rightTables.size() == 1) {
            rightTables.get(0).setType("join table");
            rightTables.get(0).setJoinType(join.getJoinType().toString());
            if(join.getCondition() != null) {
                rightTables.get(0).setJoinCondition(join.getCondition().toString());
            }
        }
        tables.addAll(leftTables);
        tables.addAll(rightTables);
        return tables;
    }

    @Override
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        return getTables();
    }
}
