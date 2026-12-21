package cn.axdxa.common.mineru.model;

import java.util.List;

/**
 * 单个文件的批量解析结果。
 *
 * @param fileName     文件名
 * @param state        云端最终状态
 * @param result       解析产物；失败时为 null
 * @param errorMessage 失败原因；成功时为 null
 * @author axdxa
 */
public record MineruFileOutcome(String fileName, String state, MineruParseResult result, String errorMessage) {

    /**
     * 是否解析成功。
     *
     * @return 成功返回 true
     */
    public boolean success() {
        return result != null;
    }
}
