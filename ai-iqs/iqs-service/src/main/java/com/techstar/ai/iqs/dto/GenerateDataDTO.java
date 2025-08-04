package com.techstar.ai.iqs.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@Schema(description = "表格数据下载")
public class GenerateDataDTO extends PageDTO {
    @NotBlank(message = "sqlId不能为空")
    @Schema(description = "sql的唯一标识")
    private String sqlId;

    @NotBlank(message = "chatId不能为空")
    @Schema(description = "会话的唯一标识")
    private String chatId;

    @Schema(description = "名称")
    @NotBlank(message = "名称不能为空")
    private String name;

}
