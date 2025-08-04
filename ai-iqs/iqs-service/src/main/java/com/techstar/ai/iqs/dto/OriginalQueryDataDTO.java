package com.techstar.ai.iqs.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.validator.constraints.Length;

@Setter
@Getter
@Schema(description = "查找其它参数")
public class OriginalQueryDataDTO extends PageDTO {

    @Schema(description = "数据源id")
    private String dataSourceId;
    @Schema(description = "数据表")
    @NotBlank(message = "数据表不能为空")
    private String table;

}
