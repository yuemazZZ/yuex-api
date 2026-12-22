package cn.axdxa.biz.ai.agent.domain.bo;

import cn.axdxa.common.core.validate.AddGroup;
import cn.axdxa.common.core.validate.EditGroup;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 外部调用方新增/修改入参（密钥由服务端生成，不接收前端传入）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiAgentCallerBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 调用方ID（修改必填） */
    @NotNull(message = "调用方ID不能为空", groups = {EditGroup.class})
    private Long callerId;

    /** 调用方编码（新增必填，创建后不可改） */
    @NotBlank(message = "调用方编码不能为空", groups = {AddGroup.class})
    @Pattern(regexp = "^[a-z][a-z0-9_-]{2,63}$",
        message = "调用方编码需以小写字母开头，仅包含小写字母、数字、下划线、中划线，长度 3~64", groups = {AddGroup.class})
    private String callerCode;

    /** 调用方名称 */
    @NotBlank(message = "调用方名称不能为空", groups = {AddGroup.class, EditGroup.class})
    @Size(max = 100, message = "调用方名称长度不能超过 100", groups = {AddGroup.class, EditGroup.class})
    private String callerName;

    /** 可选 IP 白名单（逗号分隔，空表示不限制） */
    @Size(max = 1000, message = "IP 白名单长度不能超过 1000", groups = {AddGroup.class, EditGroup.class})
    private String allowedIps;

    /** 每秒请求上限（为空用系统默认） */
    @Min(value = 1, message = "QPS 必须大于 0", groups = {AddGroup.class, EditGroup.class})
    @Max(value = 10000, message = "QPS 不能超过 10000", groups = {AddGroup.class, EditGroup.class})
    private Integer rateLimitQps;

    /** 并发上限（为空用系统默认） */
    @Min(value = 1, message = "并发上限必须大于 0", groups = {AddGroup.class, EditGroup.class})
    @Max(value = 1000, message = "并发上限不能超过 1000", groups = {AddGroup.class, EditGroup.class})
    private Integer concurrencyLimit;

    /** 状态（0启用 1停用；新增为空默认启用，修改为空保留原值） */
    private String status;

    /** 备注 */
    @Size(max = 500, message = "备注长度不能超过 500", groups = {AddGroup.class, EditGroup.class})
    private String remark;
}
