package com.techstar.ai.iqs.sql.entity;

import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Data
public class AnalyField {
    private String name;
    private String tableName;
    private String alias;
    private String expression;
    private String type;
    private String aggregateName;
    private String value;
    private String functionName;
    private Boolean isCompute = false;
    private Boolean isPrimaryKey = false;
    private List<AnalyField> subFields = new ArrayList<>();
    private List<AnalyTable> subTables = new ArrayList<>();

    public AnalyField() {}
    public String getUniqueKey() {
        if(StringUtils.isNotBlank(alias)) {
            return tableName + "." + alias;
        } else {
            return tableName + "." + name;
        }
    }
    public AnalyField(String tableName, String name, String alias) {
        this.name = name;
        this.tableName = tableName;
        this.alias = alias;
    }


    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AnalyField myClass = (AnalyField) o;
        return Objects.equals(getUniqueKey(), myClass.getUniqueKey());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getUniqueKey());
    }
}
