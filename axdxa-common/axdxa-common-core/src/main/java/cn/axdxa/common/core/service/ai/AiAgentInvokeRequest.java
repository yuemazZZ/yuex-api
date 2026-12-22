package cn.axdxa.common.core.service.ai;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 智能体调用请求（Java 后端服务与对外 HTTP 共用的入参模型）
 *
 * @author axdxa
 * @date 2026-12-22
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiAgentInvokeRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 智能体编码（必填，创建后不可改）
     */
    private String agentCode;

    /**
     * 提示词变量（键必须为智能体声明的变量名；值按字符串使用，非字符串按 JSON 序列化）
     */
    private Map<String, Object> variables;

    /**
     * 本轮显式指定的模型编码（可选，必须在智能体允许模型范围内）
     */
    private String requestedModelCode;

    /**
     * 调用方业务标识（可选，≤100 字符，仅用于检索）
     */
    private String bizKey;

    /**
     * 调用方请求ID（可选；对外 HTTP 调用必填，用于幂等）
     */
    private String requestId;

    /**
     * 调用方名称（可选；不传时默认 SERVICE）
     */
    private String callerName;

    /**
     * 会话编号（可选；开启会话记忆时必填，由调用方生成随机串，仅作为会话编号不作为身份）
     */
    private String sessionKey;

    /**
     * 最终用户标识（可选；开启会话 / 长期记忆时必填；管理端调试由登录管理员身份替代）
     */
    private String endUser;

    /**
     * 最终用户类型（可选；默认 END_USER，开启会话 / 长期记忆时与 endUser 一起构成隔离维度）
     */
    private String userType;

    /**
     * 请求构造器（在 Lombok 生成的 Builder 上追加 variable 便捷方法）
     */
    public static class AiAgentInvokeRequestBuilder {

        /**
         * 追加一个提示词变量
         *
         * @param name  变量名
         * @param value 变量值
         * @return 当前构造器
         */
        public AiAgentInvokeRequestBuilder variable(String name, Object value) {
            if (this.variables == null) {
                this.variables = new LinkedHashMap<>();
            }
            this.variables.put(name, value);
            return this;
        }
    }
}
