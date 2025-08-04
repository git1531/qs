package com.techstar.ai.iqs.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@Schema(description = "查询数据生成历史记录")
public class QueryDataHistoryDTO extends PageDTO {

    @NotBlank(message = "名称不能为空")
    @Schema(description = "名称")
    private String name;
}
