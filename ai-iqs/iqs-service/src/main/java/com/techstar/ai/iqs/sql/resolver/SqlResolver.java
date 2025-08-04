package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.SqlNode;
import java.util.ArrayList;
import java.util.List;


public class SqlResolver {
    protected List<AnalyTable> tables = new ArrayList<>();
    public List<AnalyTable> getTables() {
        return tables;
    }
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        return tables;
    }
    public SqlResolver() {
    }
    public SqlResolver(SqlNode node) {
    }

}
