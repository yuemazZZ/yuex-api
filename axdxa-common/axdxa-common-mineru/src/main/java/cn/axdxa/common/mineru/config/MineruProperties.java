package cn.axdxa.common.mineru.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * MinerU 云端文档解析配置（官方精准解析 API v4）。
 *
 * <p>配置前缀 {@code mineru}。Token 只从环境变量 {@code MINERU_API_TOKEN} 注入，
 * 仓库与默认配置都不保存真实密钥。</p>
 *
 * @author axdxa
 */
@Data
@ConfigurationProperties(prefix = "mineru")
public class MineruProperties {

    /** API 根地址；默认官方云 https://mineru.net（客户端自动补 /api/v4） */
    private String baseUrl = "https://mineru.net";

    /** API Token（Authorization: Bearer）；未配置时调用会快速失败，健康检查返回 misconfigured */
    private String token;

    /** HTTP 连接超时（毫秒） */
    private int connectTimeout = 5000;

    /** HTTP 读取超时（毫秒）；大文件上传与结果 ZIP 下载共用，最小 60 秒 */
    private int readTimeout = 300000;

    /** 同步解析轮询间隔（毫秒） */
    private long pollInterval = 3000;

    /** 同步解析总超时（秒）；超时后抛出异常，任务仍可能在云端继续执行 */
    private long parseTimeout = 1500;

    /** 单次批量解析的文件数上限；官方单次申请上传链接不超过 200 个 */
    private int maxBatchFiles = 200;

    /** 单文件大小上限（字节）；默认官方 200MB，配置只能调小不能超过官方值 */
    private long maxFileSizeBytes = 200L * 1024 * 1024;

    /** 主解析模型：vlm / pipeline / MinerU-HTML；旧名 hybrid/vlm-engine 统一归一化为 vlm */
    private String modelVersion = "vlm";

    /** 异常兜底模型，空值或与主模型相同表示关闭；批量解析不启用兜底 */
    private String fallbackModelVersion = "";

    /** 是否启用 OCR；扫描件需要，对应提交参数 is_ocr */
    private boolean ocrEnabled = false;

    /** 文档语言；对应提交参数 language */
    private String language = "ch";

    /** 是否解析公式；对应 enable_formula */
    private boolean formulaEnable = true;

    /** 是否解析表格；对应 enable_table */
    private boolean tableEnable = true;

    /** 额外导出格式：docx / html / latex；为空不传，MinerU-HTML 源文件无效 */
    private List<String> extraFormats = new ArrayList<>();

    /** URL 解析是否绕过云端缓存；仅 URL 模式有效 */
    private boolean noCache = false;

    /** URL 缓存容忍时间（秒）；仅 URL 模式且 noCache=false 时有效 */
    private int cacheTolerance = 900;
}
