package com.techstar.ai.iqs.domain.dto;

import com.techstar.ai.iqs.domain.entity.IqsDbInfo;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @author lilei
 * @create 2025-07-30-2025/7/30
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class GraphDbInfoDto extends IqsDbInfo {

    private Integer version;

}
