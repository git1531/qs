package com.techstar.ai.iqs.chat.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.techstar.ai.iqs.domain.entity.IqsDbInfo;
import com.techstar.ai.iqs.domain.entity.IqsDbTableInfo;
import com.techstar.ai.iqs.mapper.IqsDbInfoMapper;
import com.techstar.ai.iqs.mapper.IqsDbTableInfoMapper;
import com.techstar.ai.iqs.vo.ResultVO;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.apache.calcite.sql.SqlCall;
import org.apache.calcite.sql.SqlIdentifier;
import org.apache.calcite.sql.SqlNode;
import org.apache.calcite.sql.parser.SqlParser;
import org.apache.calcite.sql.util.SqlBasicVisitor;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class TableHeatService {

    @Autowired
    private IqsDbInfoMapper iqsDbInfoMapper;

    @Autowired
    private IqsDbTableInfoMapper iqsDbTableInfoMapper;

    public void recordTableHeat(ResultVO resultVO, String dataSourceId) {
        List<IqsDbInfo> iqsDbInfoList = iqsDbInfoMapper.selectList(
                new LambdaQueryWrapper<IqsDbInfo>().eq(IqsDbInfo::getDataSourceId, dataSourceId));

        if (CollectionUtils.isNotEmpty(iqsDbInfoList)) {
            Long dbId = iqsDbInfoList.stream().findFirst().get().getId();
            String sql = resultVO.getSql();

            try {
                List<String> tableList = parseTables(sql);
                log.info("热度数据dbId:{},tableList:{}", dbId, tableList);

                if (!tableList.isEmpty()) {
                    UpdateWrapper<IqsDbTableInfo> updateWrapper = new UpdateWrapper<>();
                    updateWrapper.setSql("heat = heat + 1"); // 在当前值基础上加1
                    updateWrapper.lambda().eq(IqsDbTableInfo::getDbId, dbId)
                            .in(IqsDbTableInfo::getName, tableList);
                    iqsDbTableInfoMapper.update(null, updateWrapper);
                }
            } catch (JSQLParserException e) {
                log.error("sql解析异常", e);
            }
        }
    }

    public static List<String> parseTables(String sql) throws JSQLParserException {
        try{
            net.sf.jsqlparser.statement.Statement statement = CCJSqlParserUtil.parse(sql);
            TablesNamesFinder tablesNamesFinder = new TablesNamesFinder();
            return tablesNamesFinder.getTableList(statement);
        }catch (Exception e){
            try{
                return parseSelectTables(sql);
            }catch (Exception e2){
                log.error("无法解析的sql为:{}",sql);
            }
        }
        return null;
    }


    public static List<String> parseSelectTables(String sql) {
        List<String> tables = new ArrayList<>();
        try {
            SqlParser parser = SqlParser.create(sql);
            SqlNode node = parser.parseQuery();
            node.accept(new SqlBasicVisitor<Void>() {
                @Override
                public Void visit(SqlIdentifier id) {
                    if (id.names.size() > 1) { // 可能是表名或表名.列名
                        tables.add(id.names.get(0));
                    }
                    return null;
                }

                @Override
                public Void visit(SqlCall call) {
                    if (call.getOperator().getName().equalsIgnoreCase("FROM") ||
                            call.getOperator().getName().equalsIgnoreCase("JOIN")) {
                        for (SqlNode operand : call.getOperandList()) {
                            if (operand instanceof SqlIdentifier) {
                                tables.add(((SqlIdentifier) operand).getSimple());
                            }
                        }
                    }
                    return super.visit(call);
                }
            });

        } catch (Exception e) {
            e.printStackTrace();
        }
        return tables;
    }

}
