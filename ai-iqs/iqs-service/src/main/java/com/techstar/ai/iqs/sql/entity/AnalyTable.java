package com.techstar.ai.iqs.sql.entity;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Data
public class AnalyTable {
    private String name;
    private String alias;
    private String expression;
    private String schema;
    private String type;
    private String joinType;
    private String joinCondition;
    private Boolean isRealTable = true;
    private String where;
    private List<AnalyField> fields = new ArrayList<>();
    private List<AnalyTable> subTables = new ArrayList<>();
    private List<AnalyTable> whereTables = new ArrayList<>();

    public String getUniqueKey() {
        return schema + "." + name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AnalyTable myClass = (AnalyTable) o;
        return Objects.equals(getUniqueKey(), myClass.getUniqueKey());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getUniqueKey());
    }
}
