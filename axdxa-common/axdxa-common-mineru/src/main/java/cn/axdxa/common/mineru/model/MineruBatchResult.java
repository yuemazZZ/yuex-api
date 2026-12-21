package cn.axdxa.common.mineru.model;

import java.util.List;

/**
 * 批量解析结果。
 *
 * <p>批量任务中单个文件失败不影响其它文件：失败项保留状态与原因，
 * 调用方按项处理（成功项继续入库，失败项重试或人工复核）。</p>
 *
 * @param batchId 云端批量任务号
 * @param model   本次使用的模型
 * @param files   按提交顺序排列的每项结果
 * @author axdxa
 */
public record MineruBatchResult(String batchId, String model, List<MineruFileOutcome> files) {

    /**
     * 是否全部成功。
     *
     * @return 所有文件均解析成功时 true
     */
    public boolean allSucceeded() {
        return files != null && !files.isEmpty() && files.stream().allMatch(MineruFileOutcome::success);
    }

    /**
     * 成功数量。
     *
     * @return 解析成功的文件数
     */
    public long succeededCount() {
        return files == null ? 0 : files.stream().filter(MineruFileOutcome::success).count();
    }

    /**
     * 取第一项结果（单文件解析时使用）。
     *
     * @return 第一项；无结果时为 null
     */
    public MineruFileOutcome first() {
        return files == null || files.isEmpty() ? null : files.get(0);
    }
}