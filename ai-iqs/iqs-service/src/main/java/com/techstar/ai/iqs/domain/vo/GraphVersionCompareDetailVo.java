package com.techstar.ai.iqs.domain.vo;

import com.techstar.ai.iqs.domain.entity.IqsDbGraphVersionHistoryRecord;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author lilei
 * @create 2025-07-30-2025/7/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class GraphVersionCompareDetailVo extends IqsDbGraphVersionHistoryRecord {

    private GraphVersionTableChangeVo tableChange;

    private GraphVersionFkChangeVo fkChange;

}
