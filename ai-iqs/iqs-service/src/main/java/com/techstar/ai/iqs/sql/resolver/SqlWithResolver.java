package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.SqlNode;
import org.apache.calcite.sql.SqlWith;
import org.apache.calcite.sql.SqlWithItem;

import java.util.List;

public class SqlWithResolver extends SqlResolver {
    private SqlWith with;
    public SqlWithResolver(SqlWith node) {
        this.with = node;
    }
    @Override
    public List<AnalyTable> getTables() {
        SqlResolver resolver = SqlResolverFactory.createSqlResolver(with.body);
        List<AnalyTable> list = resolver.getTables();
        tables.addAll(list);
        for(SqlNode with : with.withList) {
            SqlWithItem sqlWithItem = (SqlWithItem) with;
            resolver = SqlResolverFactory.createSqlResolver(sqlWithItem.query);
            List<AnalyTable> tlist = resolver.getTables();
            if(tlist.size() > 0) {
                AnalyTable ti = new AnalyTable();
                ti.setName(sqlWithItem.name.toString());
                ti.setSubTables(tlist);
                ti.setType("with");
                list.get(0).getSubTables().add(ti);
            }
        }
        return tables;
    }

    @Override
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        return getTables();
    }
}
