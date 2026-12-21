package cn.axdxa.common.mineru.service;

import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.mineru.client.MineruApiClient;
import cn.axdxa.common.mineru.config.MineruProperties;
import cn.axdxa.common.mineru.model.MineruBatchResult;
import cn.axdxa.common.mineru.model.MineruFile;
import cn.axdxa.common.mineru.model.MineruFileOutcome;
import cn.axdxa.common.mineru.model.MineruParseResult;
import cn.axdxa.common.mineru.model.MineruTaskState;
import cn.axdxa.common.mineru.model.MineruUrl;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * MinerU 云端文档解析服务：提交（单文件 / 批量 / URL）、轮询批量状态、逐项下载并安全解包结果 ZIP。
 *
 * <p>只负责解析与结果解包，不直接写数据库/对象存储；资料库等业务按需调用并写入自己的存储。
 * 页码 {@code startPageId/endPageId} 从 0 开始，由客户端转换为云端 1 起始的 page_ranges（仅单文件路径支持）。</p>
 *
 * <p>批量解析按“整批提交 + 整批轮询 + 逐项下载”处理：单个文件失败只影响该项结果，成功项照常返回；
 * 批量路径不启用兜底模型（避免整批重复消耗额度）。单文件路径在主模型失败时可按配置切换一次兜底模型
 * （鉴权、参数、额度类错误不切换）。</p>
 *
 * @author axdxa
 */
@Slf4j
public class MineruParseService {

    /** 允许连续查询状态失败的最多次数 */
    private static final int MAX_CONSECUTIVE_STATUS_FAILURES = 5;

    /** 解包时单成员大小上限，防压缩炸弹 */
    private static final long MAX_ENTRY_BYTES = 50L * 1024 * 1024;

    /** 解包时成员数量上限，覆盖常见多页扫描件图片集 */
    private static final int MAX_FILES_PER_ZIP = 2000;

    /** 解包后总大小上限 */
    private static final long MAX_TOTAL_BYTES = 512L * 1024 * 1024;

    /** API 客户端 */
    private final MineruApiClient apiClient;

    /** 解析配置（轮询间隔、总超时、主/兜底模型） */
    private final MineruProperties properties;

    /**
     * 创建解析服务。
     *
     * @param apiClient  API 客户端
     * @param properties 解析配置
     */
    public MineruParseService(MineruApiClient apiClient, MineruProperties properties) {
        this.apiClient = apiClient;
        this.properties = properties;
    }

    // ------------------------------------------------------------------ 单文件

    /**
     * 解析整份文件（同步等待云端完成）。
     *
     * @param content  文件字节
     * @param fileName 原始文件名
     * @return 解包后的云端产物
     */
    public MineruParseResult parse(byte[] content, String fileName) {
        return parse(content, fileName, 0, null);
    }

    /**
     * 解析文件的指定页范围（同步等待云端完成，使用配置的主模型）。
     *
     * @param content     文件字节
     * @param fileName    原始文件名
     * @param startPageId 起始页（0 起始）
     * @param endPageId   结束页（0 起始）；null 表示最后一页
     * @return 解包后的云端产物
     */
    public MineruParseResult parse(byte[] content, String fileName, int startPageId, Integer endPageId) {
        return parseWithFallback(content, fileName, startPageId, endPageId);
    }

    /**
     * 按指定模型解析指定页范围；显式指定模型时不切换兜底模型。
     *
     * @param content      文件字节
     * @param fileName     原始文件名
     * @param startPageId  起始页（0 起始）
     * @param endPageId    结束页（0 起始）；null 表示最后一页
     * @param modelVersion 显式模型；null/空使用主模型并启用兜底
     * @return 解包后的云端产物
     */
    public MineruParseResult parse(byte[] content, String fileName, int startPageId, Integer endPageId,
                                   String modelVersion) {
        List<MineruFile> files = List.of(new MineruFile(fileName, content));
        List<String> pageRanges = java.util.Collections.singletonList(MineruApiClient.buildPageRanges(startPageId, endPageId));
        if (modelVersion != null && !modelVersion.isBlank()) {
            return extractSingle(runLocalBatch(files, pageRanges, modelVersion, "单文件解析"));
        }
        return parseWithFallback(content, fileName, startPageId, endPageId);
    }

    /** 单文件：主模型失败时可按配置切换一次兜底模型。 */
    private MineruParseResult parseWithFallback(byte[] content, String fileName,
                                                int startPageId, Integer endPageId) {
        String pageRange = MineruApiClient.buildPageRanges(startPageId, endPageId);
        List<MineruFile> files = List.of(new MineruFile(fileName, content));
        String primaryModel = apiClient.effectiveModelVersion();
        try {
            return extractSingle(runLocalBatch(files, java.util.Collections.singletonList(pageRange), primaryModel, "单文件解析"));
        } catch (ServiceException primaryError) {
            String fallback = fallbackModel(primaryModel);
            if (fallback == null || !isRetryableForFallback(primaryError)) {
                throw primaryError;
            }
            log.warn("MinerU 主模型解析失败，改用兜底模型 {}：file={}，原因={}",
                fallback, fileName, primaryError.getMessage());
            try {
                return extractSingle(runLocalBatch(files, java.util.Collections.singletonList(pageRange), fallback, "单文件解析（兜底模型）"));
            } catch (ServiceException fallbackError) {
                fallbackError.addSuppressed(primaryError);
                throw fallbackError;
            }
        }
    }

    /** 把单文件批量结果转成解析产物；失败项抛出原始失败原因。 */
    private MineruParseResult extractSingle(MineruBatchResult batch) {
        MineruFileOutcome outcome = batch.first();
        if (outcome == null) {
            throw new ServiceException("MinerU 批量任务无返回结果（batchId=" + batch.batchId() + "）");
        }
        if (!outcome.success()) {
            throw new ServiceException("MinerU 解析失败（状态=" + outcome.state() + "）：" + outcome.errorMessage()
                + " [batchId=" + batch.batchId() + "，model=" + batch.model() + "]");
        }
        return outcome.result();
    }

    // ------------------------------------------------------------------ 批量本地文件

    /**
     * 批量解析本地文件（整份文件，主模型，不启用兜底）。
     *
     * <p>一次提交全部文件，云端逐项排队解析；结果按提交顺序返回，单项失败不影响其它项。</p>
     *
     * @param files 文件列表（1~200 个，单文件 ≤ 200MB）
     * @return 批量结果
     */
    public MineruBatchResult parseBatch(List<MineruFile> files) {
        return runLocalBatch(files, null, apiClient.effectiveModelVersion(), "批量解析");
    }

    /**
     * 批量解析本地文件（指定模型）。
     *
     * @param files        文件列表
     * @param modelVersion 显式模型；null/空使用主模型
     * @return 批量结果
     */
    public MineruBatchResult parseBatch(List<MineruFile> files, String modelVersion) {
        return runLocalBatch(files, null, modelVersion, "批量解析");
    }

    /**
     * 批量解析远程 URL（文件已在线可访问时使用，省去本地字节上传）。
     *
     * @param urls URL 列表（1~200 个）
     * @return 批量结果
     */
    public MineruBatchResult parseUrls(List<MineruUrl> urls) {
        return parseUrls(urls, null);
    }

    /**
     * 批量解析远程 URL（指定模型）。
     *
     * @param urls         URL 列表
     * @param modelVersion 显式模型；null/空使用主模型
     * @return 批量结果
     */
    public MineruBatchResult parseUrls(List<MineruUrl> urls, String modelVersion) {
        long begin = System.currentTimeMillis();
        String model = resolveModel(modelVersion);
        String batchId = apiClient.submitUrlBatch(urls, model);
        log.info("已提交 MinerU URL 批量解析：batchId={}，文件数={}，model={}", batchId, urls.size(), model);
        List<String> expectedNames = new ArrayList<>();
        for (MineruUrl url : urls) {
            expectedNames.add(url.fileName() == null || url.fileName().isBlank() ? url.url() : url.fileName());
        }
        return awaitBatch(batchId, expectedNames, model, begin, urls.size() == 1 ? "URL 单文件解析" : "URL 批量解析");
    }

    /** 本地文件批量解析：提交后轮询批量状态，逐项下载解包。 */
    private MineruBatchResult runLocalBatch(List<MineruFile> files, List<String> pageRanges,
                                            String modelVersion, String scenario) {
        long begin = System.currentTimeMillis();
        String model = resolveModel(modelVersion);
        String batchId = pageRanges == null
            ? apiClient.submitBatch(files, model)
            : apiClient.submitBatchWithPageRanges(files, pageRanges, model);
        log.info("已提交 MinerU {}：batchId={}，文件数={}，model={}，耗时={}ms",
            scenario, batchId, files.size(), model, System.currentTimeMillis() - begin);
        List<String> expectedNames = new ArrayList<>();
        for (MineruFile file : files) {
            expectedNames.add(file.name());
        }
        return awaitBatch(batchId, expectedNames, model, begin, scenario);
    }

    /**
     * 继续等待已提交的批量任务并下载结果（服务重启、异步线程恢复等场景）。
     *
     * <p>本方法不重新提交任务，只按 {@code batchId} 轮询；文件名列表用于在云端未回传
     * {@code file_name} 时给结果命名，顺序需与最初提交顺序一致。</p>
     *
     * @param batchId         云端批量任务号
     * @param expectedFileNames 提交顺序对应的文件名；可为空（此时用云端返回名或序号）
     * @return 批量结果（逐项成功/失败）
     */
    public MineruBatchResult awaitBatch(String batchId, List<String> expectedFileNames) {
        if (batchId == null || batchId.isBlank()) {
            throw new ServiceException("MinerU 批量任务号为空");
        }
        List<String> names = expectedFileNames;
        if (names == null || names.isEmpty()) {
            // 未传文件名时按云端第一次返回的条目数推断，避免多文件批次只处理第一项。
            List<MineruTaskState> probe = apiClient.batchStates(batchId);
            List<String> derived = new ArrayList<>();
            for (MineruTaskState state : probe) {
                derived.add(state.fileName().isBlank() ? "file-" + state.index() : state.fileName());
            }
            names = derived.isEmpty() ? List.of("file-0") : derived;
        }
        return awaitBatch(batchId, names, apiClient.effectiveModelVersion(),
            System.currentTimeMillis(), "批量任务续查");
    }

    /**
     * 轮询批量任务直到全部终态（done/failed），随后逐项下载并解包。
     *
     * <p>状态查询容忍偶发失败（连续 5 次中止）；超时异常带上 batchId 便于在控制台排查。
     * 单项下载/解包失败记入该项结果，不中断整批。</p>
     */
    private MineruBatchResult awaitBatch(String batchId, List<String> expectedNames,
                                         String model, long begin, String scenario) {
        long deadline = begin + Math.max(1L, properties.getParseTimeout()) * 1000L;
        int expected = expectedNames.size();
        int consecutiveFailures = 0;
        List<MineruTaskState> states = List.of();
        while (true) {
            try {
                states = apiClient.batchStates(batchId);
                consecutiveFailures = 0;
                if (states.size() >= expected && states.stream().allMatch(MineruTaskState::isTerminal)) {
                    break;
                }
            } catch (RuntimeException e) {
                consecutiveFailures++;
                if (consecutiveFailures >= MAX_CONSECUTIVE_STATUS_FAILURES) {
                    throw new ServiceException("查询 MinerU 批量任务状态连续失败：" + e.getMessage()
                        + "（batchId=" + batchId + "）");
                }
                log.warn("查询 MinerU 批量任务状态失败（第 {} 次，batchId={}）：{}",
                    consecutiveFailures, batchId, e.getMessage());
            }
            long remainingMs = deadline - System.currentTimeMillis();
            if (remainingMs <= 0) {
                throw new ServiceException("等待 MinerU 解析超时（" + properties.getParseTimeout() + " 秒）：batchId="
                    + batchId + "，已完成 " + states.stream().filter(MineruTaskState::isTerminal).count()
                    + "/" + expected + " 个文件，任务可能仍在云端执行");
            }
            sleep(Math.min(Math.max(1L, properties.getPollInterval()), remainingMs));
        }

        List<MineruFileOutcome> outcomes = new ArrayList<>();
        for (int i = 0; i < expected; i++) {
            MineruTaskState state = i < states.size() ? states.get(i) : null;
            String fileName = state != null && !state.fileName().isBlank()
                ? state.fileName() : expectedNames.get(i);
            if (state == null) {
                outcomes.add(new MineruFileOutcome(fileName, "unknown", null, "云端未返回该文件的任务状态"));
                continue;
            }
            if (state.isFailed()) {
                outcomes.add(new MineruFileOutcome(fileName, state.state(), null,
                    state.errMsg().isBlank() ? "解析失败" : state.errMsg()));
                continue;
            }
            if (state.fullZipUrl().isBlank()) {
                outcomes.add(new MineruFileOutcome(fileName, state.state(), null, "完成状态缺少 full_zip_url"));
                continue;
            }
            try {
                byte[] zip = apiClient.downloadZip(state.fullZipUrl());
                outcomes.add(new MineruFileOutcome(fileName, state.state(),
                    unzip(batchId + "#" + i, zip), null));
            } catch (ServiceException e) {
                log.warn("MinerU 单项结果下载/解包失败：batchId={}，file={}，原因={}", batchId, fileName, e.getMessage());
                outcomes.add(new MineruFileOutcome(fileName, state.state(), null, e.getMessage()));
            }
        }
        MineruBatchResult result = new MineruBatchResult(batchId, model, outcomes);
        log.info("MinerU {}完成：batchId={}，成功={}，失败={}，耗时={}ms",
            scenario, batchId, result.succeededCount(),
            outcomes.size() - result.succeededCount(), System.currentTimeMillis() - begin);
        return result;
    }

    // ------------------------------------------------------------------ 解包与配置

    /** 解包 ZIP：只保留相对路径，跳过目录与危险名称，限制数量与大小。 */
    private static MineruParseResult unzip(String taskId, byte[] zip) {
        if (zip == null || zip.length == 0) {
            throw new ServiceException("MinerU 解析结果为空");
        }
        Map<String, byte[]> files = new LinkedHashMap<>();
        long totalBytes = 0;
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zip))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    zis.closeEntry();
                    continue;
                }
                String name = safeEntryName(entry.getName());
                if (files.size() >= MAX_FILES_PER_ZIP) {
                    throw new ServiceException("MinerU 结果包含过多文件（超过 " + MAX_FILES_PER_ZIP + "），拒绝解包");
                }
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                int read;
                long entryBytes = 0;
                while ((read = zis.read(buffer)) != -1) {
                    entryBytes += read;
                    totalBytes += read;
                    if (entryBytes > MAX_ENTRY_BYTES) {
                        throw new ServiceException("MinerU 结果文件过大（超过 50MB）：" + name);
                    }
                    if (totalBytes > MAX_TOTAL_BYTES) {
                        throw new ServiceException("MinerU 结果总大小过大（超过 512MB），拒绝解包");
                    }
                    bos.write(buffer, 0, read);
                }
                files.put(name, bos.toByteArray());
                zis.closeEntry();
            }
        } catch (java.util.zip.ZipException e) {
            throw new ServiceException("MinerU 结果 ZIP 解包失败：" + e.getMessage());
        } catch (IOException | IllegalArgumentException e) {
            throw new ServiceException("MinerU 结果 ZIP 解包失败：" + e.getMessage());
        }
        if (files.isEmpty()) {
            throw new ServiceException("MinerU 结果 ZIP 不含任何文件（batchId=" + taskId + "）");
        }
        return new MineruParseResult(taskId, files);
    }

    /** 清洗 ZIP 成员路径：去掉绝对路径/盘符/.. 并统一为 /；清洗后为空的目录项跳过。 */
    private static String safeEntryName(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "unnamed";
        }
        String name = rawName.replace('\\', '/');
        while (name.startsWith("/")) {
            name = name.substring(1);
        }
        StringBuilder sb = new StringBuilder();
        for (String seg : name.split("/")) {
            if (seg.isBlank() || ".".equals(seg)) {
                continue;
            }
            String safe = "..".equals(seg) ? "_" : seg.replaceAll("[\\\\:\\p{Cntrl}]", "_");
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(safe);
        }
        return sb.length() == 0 ? "unnamed" : sb.toString();
    }

    /** 显式模型优先；为空时使用当前主模型。 */
    private String resolveModel(String modelVersion) {
        if (modelVersion == null || modelVersion.isBlank()) {
            return apiClient.effectiveModelVersion();
        }
        return MineruApiClient.normalizeModelVersion(modelVersion, apiClient.effectiveModelVersion());
    }

    /** 主模型 → 兜底模型；未配置、与主模型相同或已在使用兜底时返回 null。 */
    private String fallbackModel(String effectiveModel) {
        String fallback = apiClient.effectiveFallbackModelVersion();
        if (fallback == null || fallback.isBlank() || fallback.equalsIgnoreCase(effectiveModel)) {
            return null;
        }
        return fallback;
    }

    /** 只有瞬态/模型故障才值得切换兜底模型；鉴权、参数、额度与中断类错误直接抛出。 */
    static boolean isRetryableForFallback(RuntimeException error) {
        if (!(error instanceof ServiceException) || error.getMessage() == null) {
            return false;
        }
        String msg = error.getMessage();
        if (msg.contains("未配置 MinerU API Token") || msg.contains("上传文件内容为空")
            || msg.contains("页码范围非法") || msg.contains("被中断") || msg.contains("没有权限")
            || msg.contains("Token 无效") || msg.contains("文件超过云端 200MB") || msg.contains("分批提交")) {
            return false;
        }
        for (String nonRetryable : new String[]{"-60005", "-60006", "-60018", "-60019", "A0202", "A0210", "A0211", "-10002"}) {
            if (msg.contains(nonRetryable)) {
                return false;
            }
        }
        return true;
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("等待 MinerU 解析被中断");
        }
    }
}
