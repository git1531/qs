package com.techstar.ai.iqs.sql.resolver;

import org.apache.calcite.sql.*;

public class SqlResolverFactory {
    public static SqlResolver createSqlResolver(SqlNode node) {
        if (node instanceof SqlSelect) {
            return new SqlSelectResolver((SqlSelect) node);
        } else if (node instanceof SqlBasicCall) {
            return new SqlBasicCallResolver((SqlBasicCall) node);
        } else if (node instanceof SqlNodeList) {
            return new SqlNodeListResolver((SqlNodeList) node);
        } else if (node instanceof SqlOrderBy) {
            return new SqlOrderByResolver((SqlOrderBy) node);
        } else if(node instanceof SqlWith) {
            return new SqlWithResolver((SqlWith) node);
        } else if(node instanceof SqlJoin) {
            return new SqlJoinResolver((SqlJoin) node);
        } else if(node instanceof SqlIdentifier) {
            return new SqlIdentifierResolver((SqlIdentifier) node);
        } else {
            return new SqlResolver(node);
        }
    }
}
