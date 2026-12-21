package cn.axdxa.common.mineru.model;

import java.util.Locale;

/**
 * 单个文件的云端任务状态（批量结果中的一项）。
 *
 * <p>状态取值：waiting-file（等待文件上传/排队）、pending（排队中）、running（解析中）、
 * converting（格式转换中）、done（完成）、failed（失败）。</p>
 *
 * @param index       同批次内序号（0 起始），与提交顺序一致
 * @param fileName    云端记录的文件名
 * @param dataId      提交时给出的业务数据 ID
 * @param state       任务状态
 * @param errMsg      失败原因（state=failed 时有效）
 * @param fullZipUrl  结果 ZIP 地址（state=done 时有效）
 * @author axdxa
 */
public record MineruTaskState(int index, String fileName, String dataId, String state,
                              String errMsg, String fullZipUrl) {

    /**
     * 是否已完成。
     *
     * @return state 为 done/completed/success/finished 时 true
     */
    public boolean isDone() {
        String s = state == null ? "" : state.toLowerCase(Locale.ROOT);
        return s.contains("done") || s.contains("complet") || s.contains("success") || s.contains("finish");
    }

    /**
     * 是否已失败。
     *
     * @return state 为 failed/error/cancel 时 true
     */
    public boolean isFailed() {
        String s = state == null ? "" : state.toLowerCase(Locale.ROOT);
        return "failed".equals(s) || s.contains("fail") || s.contains("error") || s.contains("cancel");
    }

    /**
     * 是否为终态（完成或失败）。
     *
     * @return 终态返回 true
     */
    public boolean isTerminal() {
        return isDone() || isFailed();
    }
}
