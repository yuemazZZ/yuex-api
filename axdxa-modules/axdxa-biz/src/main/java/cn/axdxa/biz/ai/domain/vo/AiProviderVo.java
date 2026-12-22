package cn.axdxa.biz.ai.domain.vo;

import cn.axdxa.biz.ai.domain.AiProvider;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.Date;

/**
 * AI 供应商视图对象（不包含凭据密文与明文密钥）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@AutoMapper(target = AiProvider.class)
public class AiProviderVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 供应商ID
     */
    private Long providerId;

    /**
     * 供应商名称（管理端展示）
     */
    private String providerName;

    /**
     * 协议/适配器类型
     */
    private String protocol;

    /**
     * 接口根地址
     */
    private String baseUrl;

    /**
     * 是否已配置凭据（仅返回布尔值，不返回密文）
     */
    private Boolean hasCredential;

    /**
     * 凭据掩码提示（如 ****abcd）
     */
    private String credentialHint;

    /**
     * 非敏感协议扩展配置（JSON 对象）
     */
    private String configJson;

    /**
     * 状态（0启用 1停用）
     */
    private String status;

    /**
     * 显示顺序（升序）
     */
    private Integer sortOrder;

    /**
     * 备注
     */
    private String remark;

    /**
     * 创建时间
     */
    private Date createTime;

    /**
     * 更新时间
     */
    private Date updateTime;
}
