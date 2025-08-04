package com.techstar.ai.iqs.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class QueryDataDTO extends PageDTO {

    @Schema()
    @NotBlank(message = "sqlId不能为空")
    private String sqlId;
    
    @Schema()
    @NotBlank(message = "chatId不能为空")
    private String chatId;

}
