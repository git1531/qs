package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyField;
import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.*;

import java.util.ArrayList;
import java.util.List;

public class SqlSelectResolver extends SqlResolver{
    private SqlSelect select;
    public SqlSelectResolver(SqlSelect node) {
        this.select = node;
    }
    @Override
    public List<AnalyTable> getTables() {
        List<AnalyTable> tables = new ArrayList<>();
        SqlResolver childNodeResolver = SqlResolverFactory.createSqlResolver(select.getFrom());
        List<AnalyTable> list = childNodeResolver.getTables(true);
        AnalyTable analyTable = null;
        if(list == null || list.size() == 0) {
            analyTable = new AnalyTable();
            analyTable.setName("无名表");
            analyTable.setIsRealTable(false);
        } else if(list.size() == 1) {
            if(list.get(0).getFields() != null && list.get(0).getFields().size() > 0) {
                analyTable = new AnalyTable();
                analyTable.setSubTables(list);
            } else {
                analyTable = list.get(0);
            }
        } else if(list.size() > 1){
            analyTable = new AnalyTable();
            analyTable.setSubTables(list);
        }
        tables.add(analyTable);
        if(select.getWhere() != null) {
            childNodeResolver = SqlResolverFactory.createSqlResolver(select.getWhere());
            analyTable.getWhereTables().addAll(childNodeResolver.getTables());
            analyTable.setWhere(select.getWhere().toString());
        }

        // 提取 SELECT 子句中的字段
        SqlNodeList selectList = select.getSelectList();
        List<AnalyField> analyFields = new ArrayList<>();
        for (SqlNode selectItem : selectList) {
            AnalyField analyField = new AnalyField();
            if (selectItem instanceof SqlSelect) {
                childNodeResolver = SqlResolverFactory.createSqlResolver(selectItem);
                List<AnalyTable> tmpList = childNodeResolver.getTables();
                if(tmpList.size() > 0) {
                    analyField.getSubTables().addAll(tmpList);
                    analyField.setTableName(tmpList.get(0).getName());
                }
            } else if (selectItem instanceof SqlCall) {
                // 处理复杂表达式（如别名或函数调用）
                SqlCall sqlCall = (SqlCall) selectItem;
                for(int i = 0; i < sqlCall.getOperandList().size(); i++) {
                    childNodeResolver = SqlResolverFactory.createSqlResolver(sqlCall.getOperandList().get(i));
                    List<AnalyTable> tmpList = childNodeResolver.getTables();
                    if(tmpList.size() > 0) {
                        analyField.getSubTables().addAll(tmpList);
                        analyField.setTableName(tmpList.get(0).getName());
                    }
                }
            }
            analyFields.add(analyField);
        }
        analyTable.setFields(analyFields);
        return tables;
    }

    @Override
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        return getTables();
    }
}
