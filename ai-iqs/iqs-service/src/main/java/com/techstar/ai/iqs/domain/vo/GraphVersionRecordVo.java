package com.techstar.ai.iqs.domain.vo;

import com.techstar.ai.iqs.domain.entity.IqsDbGraphVersionHistoryRecord;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author lilei
 * @create 2025-07-29-2025/7/29
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class GraphVersionRecordVo extends IqsDbGraphVersionHistoryRecord {

    private String typeComment;

}
