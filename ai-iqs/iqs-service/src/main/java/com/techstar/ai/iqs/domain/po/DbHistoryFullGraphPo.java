package com.techstar.ai.iqs.domain.po;

import com.techstar.ai.iqs.domain.entity.IqsDbColumnInfo;
import com.techstar.ai.iqs.domain.entity.IqsDbForeignKeyInfo;
import com.techstar.ai.iqs.domain.entity.IqsDbInfo;
import com.techstar.ai.iqs.domain.entity.IqsDbTableInfo;
import lombok.Data;

import java.util.List;

/**
 * @author lilei
 * @create 2025-07-29-2025/7/29
 */
@Data
public class DbHistoryFullGraphPo {

    private IqsDbInfo dbInfo;

    private List<IqsDbTableInfo> tableInfoList;

    private List<IqsDbColumnInfo> columnInfoList;

    private List<IqsDbForeignKeyInfo> foreignKeyInfoList;

}
