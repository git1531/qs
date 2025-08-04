package com.techstar.ai.iqs.sql.resolver;

import com.techstar.ai.iqs.sql.entity.AnalyTable;
import org.apache.calcite.sql.SqlBasicCall;
import org.apache.calcite.sql.SqlIdentifier;
import org.apache.calcite.sql.SqlNode;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.List;


public class SqlBasicCallResolver extends SqlResolver {
    private SqlBasicCall basicCall;
    public SqlBasicCallResolver(SqlBasicCall node) {
        this.basicCall = node;
    }

    @Override
    public List<AnalyTable> getTables() {
        return getTables(false);
    }

    @Override
    public List<AnalyTable> getTables(Boolean hasSubTables) {
        if(hasSubTables) {
            AnalyTable ti = new AnalyTable();
            tables.add(ti);
            for (SqlNode operand : basicCall.getOperandList()) {
                if(operand instanceof SqlIdentifier) {
                    SqlIdentifier identifier = (SqlIdentifier) operand;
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
                } else {
                    SqlResolver resolver = SqlResolverFactory.createSqlResolver(operand);
                    List<AnalyTable> tlist = resolver.getTables();
                    ti.getSubTables().addAll(tlist);
                    if(tlist.size() > 0) {
                        if(ti.getFields() == null || ti.getFields().size() == 0) {
                            ti.setFields(new ArrayList<>(tlist.get(0).getFields()));
                        }
                        if(StringUtils.isNotBlank(basicCall.getOperator().getName()) && basicCall.getOperator().getName().toLowerCase().contains("union")) {
                            tlist.forEach(t -> {
                                for(int i = 0; i < t.getFields().size(); i++) {
                                    if(i < ti.getFields().size()) {
                                        if(StringUtils.isBlank(ti.getFields().get(i).getAlias())) {
                                            t.getFields().get(i).setAlias(ti.getFields().get(i).getName());
                                        } else {
                                            t.getFields().get(i).setAlias(ti.getFields().get(i).getAlias());
                                        }
                                    }
                                }
                            });
                        }
                        if(!"AS".equals(basicCall.getOperator().getName())) {
                            ti.setJoinType(basicCall.getOperator().getName());
                            tlist.forEach(t -> {
                                    t.setJoinType(basicCall.getOperator().getName());
                            });
                        }
                    }
                }
            }
            return tables;
        } else {
            for (SqlNode operand : basicCall.getOperandList()) {
                SqlResolver resolver = SqlResolverFactory.createSqlResolver(operand);
                List<AnalyTable> tlist = resolver.getTables();
                if(tlist.size() > 0) {
                    if(!"AS".equals(basicCall.getOperator().getName())) {
                        tlist.forEach(t -> {
                            t.setJoinType(basicCall.getOperator().getName());
                        });
                    }
                }
                tables.addAll(tlist);
            }
            return tables;
        }
    }
}
