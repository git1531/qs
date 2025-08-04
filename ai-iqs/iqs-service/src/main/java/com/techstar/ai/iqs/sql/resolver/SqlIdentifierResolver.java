package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.SqlIdentifier;

import java.util.List;

public class SqlIdentifierResolver extends SqlResolver {
    private SqlIdentifier identifier;
    public SqlIdentifierResolver(SqlIdentifier node) {
        this.identifier = node;
    }
    @Override
    public List<AnalyTable> getTables() {
        return getTables(false);
    }

    @Override
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        if(hasSubTables) {
            AnalyTable ti = new AnalyTable();
            if(identifier.names == null || identifier.names.size() == 0) {
            } else if(identifier.names.size() == 1) {
                if(ti.getName() != null && ti.getName() != "") {
                    ti.setAlias(identifier.names.get(0));
                } else {
                    ti.setName(identifier.names.get(0));
                }
            } else if(identifier.names.size() == 2) {
                ti.setSchema(identifier.names.get(0));
                ti.setName(identifier.names.get(identifier.names.size() - 1));
                ti.setAlias(identifier.names.get(identifier.names.size() - 1));
            } else {
                ti.setSchema(identifier.names.get(0));
                ti.setName(identifier.names.get(1));
                ti.setAlias(identifier.names.get(identifier.names.size() - 1));
            }
            tables.add(ti);
        }
        return tables;
    }
}
