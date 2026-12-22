package cn.axdxa.biz.ai.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI 供应商列表查询业务对象（仅用于列表筛选，不参与新增/修改）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
public class AiProviderQueryBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 供应商名称（模糊匹配）
     */
    private String providerName;

    /**
     * 协议/适配器类型（精确匹配）
     */
    private String protocol;

    /**
     * 状态（0启用 1停用，精确匹配）
     */
    private String status;
}
