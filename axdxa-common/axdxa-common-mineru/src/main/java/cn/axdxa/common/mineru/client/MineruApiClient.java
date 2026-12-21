package cn.axdxa.common.mineru.client;

import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.mineru.config.MineruProperties;
import cn.axdxa.common.mineru.model.MineruFile;
import cn.axdxa.common.mineru.model.MineruTaskState;
import cn.axdxa.common.mineru.model.MineruUrl;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * MinerU 官方云端“精准解析 API”v4 的独立 HTTP 客户端。
 *
 * <p>本地文件链路：{@code POST /api/v4/file-urls/batch} 一次申请多个上传链接 →
 * 逐个 {@code PUT}（成功后云端自动入队）→ {@code GET /api/v4/extract-results/batch/{batchId}} 查询批量结果 →
 * 逐项按 {@code full_zip_url} 下载。远程文件链路：{@code POST /api/v4/extract/task/batch}
 * 直接提交 URL，状态同样走批量查询接口。</p>
 *
 * <p>协议要点（官方文档硬约束）：</p>
 * <ul>
 *     <li>{@code file-urls/batch} 单次最多 200 个文件；上传链接有效期 24 小时；</li>
 *     <li>PUT 上传不能带 Content-Type，也不带 Authorization；</li>
 *     <li>上传完成后不需要再调提交接口，云端自动扫描排队；</li>
 *     <li>结果下载是独立 CDN 地址，不能带 Authorization；</li>
 *     <li>单个文件 ≤ 200MB、≤ 600 页，超出由云端以 -60005/-60006 拒绝。</li>
 * </ul>
 *
 * <p>只负责协议转换，不包含业务解析、稳定性投票或对象存储。</p>
 *
 * @author axdxa
 */
@Slf4j
public class MineruApiClient {

    /** 健康探测占位任务号：有效 Token 查询不存在的任务会返回“任务不存在” */
    private static final String HEALTH_PROBE_TASK_ID = "00000000-0000-0000-0000-000000000000";

    /** 官方 API 版本前缀 */
    private static final String API_PREFIX = "/api/v4";

    /** 官方文档给出的单文件大小上限 */
    public static final long MAX_SOURCE_BYTES = 200L * 1024 * 1024;

    /** 官方文档给出的单次批量文件数上限 */
    public static final int MAX_BATCH_FILES = 200;

    /** 允许的额外导出格式 */
    private static final Set<String> ALLOWED_EXTRA_FORMATS = Set.of("docx", "html", "latex");

    /** 云端错误码到中文处理提示的映射 */
    private static final Map<String, String> ERROR_HINTS = Map.ofEntries(
        Map.entry("A0202", "Token 错误，请检查 mineru.token / 环境变量 MINERU_API_TOKEN"),
        Map.entry("A0211", "Token 已过期，请在 API 管理页更换后更新配置"),
        Map.entry("A0210", "Token 无效，请检查 mineru.token / 环境变量 MINERU_API_TOKEN"),
        Map.entry("-500", "请求参数错误或服务瞬态异常，请重试"),
        Map.entry("-10001", "MinerU 服务异常，请稍后重试"),
        Map.entry("-10002", "请求参数错误，请检查参数格式"),
        Map.entry("-60001", "生成上传链接失败，请稍后重试"),
        Map.entry("-60002", "获取匹配的文件格式失败，文件名/链接需带正确后缀"),
        Map.entry("-60003", "文件读取失败，请检查文件是否损坏"),
        Map.entry("-60004", "空文件，请上传有效文件"),
        Map.entry("-60005", "文件大小超限（云端限制 ≤ 200MB）"),
        Map.entry("-60006", "文件页数超限（云端限制 ≤ 600 页），请拆分或传页码范围"),
        Map.entry("-60007", "模型服务暂不可用，请稍后重试"),
        Map.entry("-60008", "文件读取超时，请检查 URL 是否可访问"),
        Map.entry("-60009", "任务提交队列已满，请稍后重试"),
        Map.entry("-60010", "解析失败，请稍后重试"),
        Map.entry("-60011", "获取有效文件失败，请确认文件已上传成功"),
        Map.entry("-60012", "找不到任务，请检查 batch_id / task_id 是否正确"),
        Map.entry("-60013", "没有权限访问该任务，只能访问自己提交的任务"),
        Map.entry("-60014", "运行中的任务不支持删除，请先等待完成或失败"),
        Map.entry("-60015", "文件转换失败，可先手动转为 PDF 后重试"),
        Map.entry("-60016", "导出格式转换失败，可更换 extra_formats 或稍后重试"),
        Map.entry("-60017", "重试次数达到上限，请等后续模型升级后重试"),
        Map.entry("-60018", "每日解析任务数量已达上限，请次日再试"),
        Map.entry("-60019", "HTML 文件解析额度不足，请次日再试"),
        Map.entry("-60020", "文件拆分失败，请稍后重试"),
        Map.entry("-60021", "读取文件页数失败，请稍后重试"),
        Map.entry("-60022", "网页读取失败，可能因网络或限频，请稍后重试")
    );

    /** 解析配置 */
    private final MineruProperties properties;

    /** 独立 JSON 实例，不依赖宿主应用全局序列化配置 */
    private final ObjectMapper objectMapper;

    /** 云端请求与结果下载共用 HTTP 客户端 */
    private final HttpClient httpClient;

    /** 归一化后的接口根地址（带 /api/v4） */
    private final String apiBase;

    /** 去除空白后的 API Token */
    private final String token;

    /**
     * 创建客户端并归一化地址与 Token。
     *
     * @param properties 解析配置
     */
    public MineruApiClient(MineruProperties properties) {
        this.properties = properties;
        this.objectMapper = new ObjectMapper();
        this.apiBase = normalizeApiBase(properties.getBaseUrl());
        this.token = properties.getToken() == null ? "" : properties.getToken().trim();
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(Math.max(1, properties.getConnectTimeout())))
            .version(HttpClient.Version.HTTP_1_1)
            .build();
        log.info("MinerU 云端客户端初始化完成：apiBase={}，modelVersion={}，fallbackModelVersion={}，tokenConfigured={}",
            apiBase, effectiveModelVersion(), effectiveFallbackModelVersion(), !token.isEmpty());
    }

    // ------------------------------------------------------------------ 本地文件批量提交

    /**
     * 提交单个本地文件（批量接口的单文件特例，支持页码范围）。
     *
     * @param content      文件字节
     * @param fileName     原始文件名
     * @param startPageId  起始页（0 起始）
     * @param endPageId    结束页（0 起始）；null 表示最后一页
     * @param modelVersion 模型；空值使用主模型
     * @return 云端批量任务号 batch_id
     */
    public String submit(byte[] content, String fileName, int startPageId, Integer endPageId, String modelVersion) {
        List<MineruFile> files = List.of(new MineruFile(fileName, content));
        List<String> pageRanges = new ArrayList<>();
        pageRanges.add(buildPageRanges(startPageId, endPageId));
        return submitLocalBatch(files, pageRanges, modelVersion);
    }

    /**
     * 提交单个本地文件（整份、主模型）。
     *
     * @param content  文件字节
     * @param fileName 原始文件名
     * @return 云端批量任务号 batch_id
     */
    public String submit(byte[] content, String fileName) {
        return submit(content, fileName, 0, null, null);
    }

    /**
     * 批量提交本地文件（整份解析，不指定页码）。
     *
     * <p>一次请求申请全部上传链接再逐个 PUT，云端会为每个文件自动创建解析任务；
     * 单次数量受 {@code mineru.max-batch-files} 与官方 200 个上限约束。</p>
     *
     * @param files        文件列表（至少 1 个）
     * @param modelVersion 模型；空值使用主模型
     * @return 云端批量任务号 batch_id
     */
    public String submitBatch(List<MineruFile> files, String modelVersion) {
        return submitLocalBatch(files, null, modelVersion);
    }

    /**
     * 批量提交本地文件并为每个文件指定页码范围。
     *
     * <p>页码由调用方按 0 起始换算后传入；同一批次各文件可以不同，未指定的文件按整份解析。</p>
     *
     * @param files      文件列表
     * @param pageRanges 与 files 对应的 page_ranges（可含 null）
     * @param modelVersion 模型
     * @return batch_id
     */
    public String submitBatchWithPageRanges(List<MineruFile> files, List<String> pageRanges,
                                            String modelVersion) {
        return submitLocalBatch(files, pageRanges, modelVersion);
    }

    /**
     * 本地文件批量提交的核心实现。
     *
     * @param files      文件列表
     * @param pageRanges 与 files 一一对应的页码范围（可全为 null）
     * @param model      模型
     * @return batch_id
     */
    private String submitLocalBatch(List<MineruFile> files, List<String> pageRanges, String modelVersion) {
        requireToken();
        validateFiles(files);
        String effectiveModel = resolveModelVersion(modelVersion, effectiveModelVersion());

        // 文件名去重：云端按 name 识别扩展名，同批次重名会导致日志与结果难以对号。
        List<String> names = uniqueNames(files);
        ObjectNode body = objectMapper.createObjectNode();
        ArrayNode fileNodes = body.putArray("files");
        for (int i = 0; i < files.size(); i++) {
            MineruFile file = files.get(i);
            ObjectNode node = fileNodes.addObject();
            node.put("name", names.get(i));
            node.put("data_id", buildDataId(names.get(i)));
            node.put("is_ocr", properties.isOcrEnabled());
            String pageRange = pageRanges != null && i < pageRanges.size() ? pageRanges.get(i) : null;
            if (pageRange != null) {
                node.put("page_ranges", pageRange);
            }
        }
        fillCommonOptions(body, effectiveModel);

        String applyError = "申请 MinerU 上传链接失败";
        HttpResult result = sendJson(HttpRequest.newBuilder(URI.create(apiBase + "/file-urls/batch"))
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofByteArray(serialize(applyError, body)))
            .build(), applyError);
        ensureHttpOk(result, applyError);
        JsonNode response = parseJson(applyError, result);
        checkCode(response, applyError);
        JsonNode data = response.path("data");
        String batchId = data.path("batch_id").asText("");
        JsonNode fileUrls = data.path("file_urls");
        if (batchId.isBlank() || !fileUrls.isArray() || fileUrls.size() != files.size()) {
            throw new ServiceException(applyError + "：响应缺少 batch_id，或 file_urls 数量与文件数不一致（"
                + files.size() + " 个文件）");
        }

        for (int i = 0; i < files.size(); i++) {
            upload(fileUrls.get(i).asText(""), files.get(i).content(), names.get(i));
        }
        log.info("MinerU 云端批量任务已提交：batchId={}，文件数={}，model={}，files={}",
            batchId, files.size(), effectiveModel, names);
        return batchId;
    }

    // ------------------------------------------------------------------ 远程 URL 批量提交

    /**
     * 批量提交远程文件 URL（文件已在线可访问时使用）。
     *
     * @param urls         URL 列表（至少 1 个，最多 200 个）
     * @param modelVersion 模型；空值使用主模型
     * @return 云端批量任务号 batch_id
     */
    public String submitUrlBatch(List<MineruUrl> urls, String modelVersion) {
        requireToken();
        if (urls == null || urls.isEmpty()) {
            throw new ServiceException("URL 解析至少需要一个文件链接");
        }
        if (urls.size() > Math.min(MAX_BATCH_FILES, Math.max(1, properties.getMaxBatchFiles()))) {
            throw new ServiceException("单次 URL 批量解析文件数超限：" + urls.size() + " 个");
        }
        String effectiveModel = resolveModelVersion(modelVersion, effectiveModelVersion());
        ObjectNode body = objectMapper.createObjectNode();
        ArrayNode fileNodes = body.putArray("files");
        for (MineruUrl url : urls) {
            URI uri = parseHttpUri(url.url(), "远程文件链接非法");
            ObjectNode node = fileNodes.addObject();
            node.put("url", uri.toString());
            String dataId = url.dataId() == null || url.dataId().isBlank()
                ? buildDataId(url.fileName() == null ? "url" : url.fileName()) : url.dataId();
            node.put("data_id", dataId);
            node.put("is_ocr", properties.isOcrEnabled());
        }
        fillCommonOptions(body, effectiveModel);
        body.put("no_cache", properties.isNoCache());
        body.put("cache_tolerance", Math.max(0, properties.getCacheTolerance()));

        String applyError = "提交 MinerU URL 批量解析失败";
        HttpResult result = sendJson(HttpRequest.newBuilder(URI.create(apiBase + "/extract/task/batch"))
            .header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofByteArray(serialize(applyError, body)))
            .build(), applyError);
        ensureHttpOk(result, applyError);
        JsonNode response = parseJson(applyError, result);
        checkCode(response, applyError);
        String batchId = response.path("data").path("batch_id").asText("");
        if (batchId.isBlank()) {
            throw new ServiceException(applyError + "：响应缺少 batch_id");
        }
        log.info("MinerU URL 批量任务已提交：batchId={}，文件数={}，model={}", batchId, urls.size(), effectiveModel);
        return batchId;
    }

    // ------------------------------------------------------------------ 批量状态与结果

    /**
     * 查询批量任务状态。
     *
     * <p>返回 {@code data.extract_result[]}，每项含 file_name / data_id / state / err_msg / full_zip_url；
     * 尚未扫描到文件时返回空列表（对应状态 waiting-file）。</p>
     *
     * @param batchId 批量任务号
     * @return 按提交顺序排列的状态列表
     */
    public List<MineruTaskState> batchStates(String batchId) {
        requireToken();
        if (batchId == null || batchId.isBlank()) {
            throw new ServiceException("MinerU 批量任务号为空");
        }
        String errorMessage = "查询 MinerU 批量任务状态失败";
        HttpResult result = sendJson(HttpRequest.newBuilder(
                URI.create(apiBase + "/extract-results/batch/" + encodePathSegment(batchId)))
            .header("Authorization", "Bearer " + token)
            .header("Accept", "application/json")
            .GET()
            .build(), errorMessage);
        ensureHttpOk(result, errorMessage);
        JsonNode payload = parseJson(errorMessage, result);
        checkCode(payload, errorMessage);

        JsonNode results = payload.path("data").path("extract_result");
        List<MineruTaskState> states = new ArrayList<>();
        if (results.isArray()) {
            int index = 0;
            for (JsonNode item : results) {
                if (!item.isObject()) {
                    continue;
                }
                states.add(new MineruTaskState(
                    index++,
                    item.path("file_name").asText(""),
                    item.path("data_id").asText(""),
                    item.path("state").asText(""),
                    item.path("err_msg").asText(""),
                    item.path("full_zip_url").asText("")));
            }
        }
        return states;
    }

    /**
     * 下载单项结果 ZIP。
     *
     * @param zipUrl 状态中的 full_zip_url
     * @return 完整 ZIP 字节
     */
    public byte[] downloadZip(String zipUrl) {
        URI uri = parseHttpUri(zipUrl, "MinerU 结果下载链接非法");
        long timeoutMs = Math.max(60_000L, properties.getReadTimeout());
        for (int attempt = 1; attempt <= 3; attempt++) {
            HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofMillis(timeoutMs))
                .GET()
                .build();
            HttpResponse<byte[]> response;
            try {
                response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
            } catch (IOException e) {
                if (attempt < 3) {
                    log.warn("下载 MinerU 解析结果网络异常（第 {} 次），1 秒后重试：{}", attempt, e.getMessage());
                    pause(1000L);
                    continue;
                }
                throw new ServiceException("下载 MinerU 解析结果失败：" + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ServiceException("下载 MinerU 解析结果被中断");
            }
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                byte[] body = response.body();
                if (body == null || body.length == 0) {
                    throw new ServiceException("MinerU 解析结果为空");
                }
                return body;
            }
            if (status >= 500 && attempt < 3) {
                log.warn("下载 MinerU 解析结果失败（HTTP {}，第 {} 次），1 秒后重试", status, attempt);
                pause(1000L);
                continue;
            }
            log.error("下载 MinerU 解析结果失败：status={}（host={}）", status, uri.getHost());
            throw new ServiceException("下载 MinerU 解析结果失败（HTTP " + status + "）");
        }
        throw new ServiceException("下载 MinerU 解析结果失败：重试次数过多");
    }

    /**
     * 健康检查（不抛异常，返回结构化状态）。
     *
     * <p>云端没有专用健康接口，用查询不存在的任务做只读探测：有效 Token 返回“找不到任务”，
     * 不消耗解析额度。返回结构的 message 不包含 Token。</p>
     *
     * @return provider / baseUrl / modelVersion / fallbackModelVersion / protocol_version /
     *         tokenConfigured / status / message，必要时带 probeCode
     */
    public JsonNode health() {
        ObjectNode info = objectMapper.createObjectNode();
        info.put("provider", "mineru-cloud");
        info.put("baseUrl", apiBase);
        info.put("modelVersion", effectiveModelVersion());
        info.put("fallbackModelVersion", effectiveFallbackModelVersion());
        info.put("protocol_version", "v4");
        info.put("tokenConfigured", !token.isEmpty());
        if (token.isEmpty()) {
            info.put("status", "misconfigured");
            info.put("message", "未配置 MinerU API Token（mineru.token / 环境变量 MINERU_API_TOKEN）");
            return info;
        }
        try {
            HttpRequest request = HttpRequest.newBuilder(
                    URI.create(apiBase + "/extract/task/" + HEALTH_PROBE_TASK_ID))
                .timeout(Duration.ofMillis(Math.max(60_000L, properties.getReadTimeout())))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json")
                .GET()
                .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int httpStatus = response.statusCode();
            String body = response.body() == null ? "" : response.body();
            String code = extractCode(body);
            info.put("probeCode", code);
            if (httpStatus == 401 || httpStatus == 403 || isTokenError(code)) {
                info.put("status", "unauthorized");
                info.put("message", "Token 无效或无权限（HTTP " + httpStatus + "）"
                    + (code.isEmpty() ? "" : "，code=" + code));
            } else if (httpStatus >= 500) {
                info.put("status", "error");
                info.put("message", "MinerU 云端服务异常（HTTP " + httpStatus + "）");
            } else if (httpStatus < 200 || httpStatus >= 300) {
                info.put("status", "unreachable");
                info.put("message", "云端请求失败（HTTP " + httpStatus + "），请检查 mineru.base-url 是否正确");
            } else {
                String msg = extractMsg(body);
                if ("0".equals(code) || "-60012".equals(code) || "-60013".equals(code)) {
                    info.put("status", "healthy");
                    info.put("message", "Token 有效，云端服务可达");
                } else if (isTokenError(code)) {
                    info.put("status", "unauthorized");
                    info.put("message", "Token 无效或已过期：" + msg);
                } else {
                    info.put("status", "error");
                    info.put("message", "云端探测返回异常（code=" + code + "）：" + msg);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            info.put("status", "unreachable");
            info.put("message", "MinerU 云端健康探测被中断");
        } catch (Exception e) {
            info.put("status", "unreachable");
            info.put("message", "无法连接 MinerU 云端：" + e.getMessage());
        }
        return info;
    }

    // ------------------------------------------------------------------ 配置解析

    /**
     * 当前生效的主模型（已归一化）。
     *
     * @return vlm / pipeline / MinerU-HTML 或配置的自定义名称
     */
    public String effectiveModelVersion() {
        return normalizeModelVersion(properties.getModelVersion(), "vlm");
    }

    /**
     * 当前生效的兜底模型；配置为空时返回空串，表示关闭兜底。
     *
     * @return 归一化模型名或空串
     */
    public String effectiveFallbackModelVersion() {
        String raw = properties.getFallbackModelVersion();
        if (raw == null || raw.isBlank()) {
            return "";
        }
        return normalizeModelVersion(raw, "");
    }

    /**
     * 归一化解析模型名称。
     *
     * @param raw            配置中的模型名
     * @param defaultVersion 原始值为空时的默认值
     * @return 归一化后的模型名；都为空时返回空串
     */
    public static String normalizeModelVersion(String raw, String defaultVersion) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            value = defaultVersion == null ? "" : defaultVersion.trim();
        }
        if (value.isEmpty()) {
            return "";
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "hybrid-engine", "vlm-engine", "hybrid", "vlm" -> "vlm";
            case "pipeline" -> "pipeline";
            case "mineru-html" -> "MinerU-HTML";
            default -> value;
        };
    }

    /**
     * 把 0 起始页范围转为云端 1 起始的 page_ranges。
     *
     * @param startPageId 起始页（负数按 0 处理）
     * @param endPageId   结束页；null 或负数表示最后一页
     * @return null 表示整份文件且不传该字段；“1”“1-6”或“3--1”
     */
    public static String buildPageRanges(int startPageId, Integer endPageId) {
        int start = Math.max(0, startPageId);
        Integer end = endPageId != null && endPageId >= 0 ? endPageId : null;
        if (start == 0 && end == null) {
            return null;
        }
        if (end != null && end < start) {
            throw new ServiceException("页码范围非法：起始页(" + start + ")不能大于结束页(" + end + ")");
        }
        if (end == null) {
            return (start + 1) + "--1";
        }
        return end == start ? String.valueOf(start + 1) : (start + 1) + "-" + (end + 1);
    }

    /**
     * 生成符合云端约束的 data_id：安全字符、最长 128 字符、带随机后缀。
     *
     * @param safeName 已清洗文件名（可空）
     * @return data_id
     */
    public static String buildDataId(String safeName) {
        String base = safeName == null ? "" : safeName;
        int dot = base.lastIndexOf('.');
        if (dot > 0) {
            base = base.substring(0, dot);
        }
        base = base.replaceAll("[^A-Za-z0-9_.-]", "_");
        if (base.length() > 80) {
            base = base.substring(0, 80);
        }
        if (base.isBlank()) {
            base = "doc";
        }
        return base + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /**
     * 清洗云端识别用文件名：去路径、非 ASCII 字符，缺合法扩展名补 .pdf。
     *
     * @param fileName 原始文件名（可空）
     * @return 可发送给 MinerU 的 ASCII 文件名
     */
    public static String sanitizeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "upload.pdf";
        }
        String name = fileName.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        int dot = name.lastIndexOf('.');
        String base = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        String cleanedBase = base.replaceAll("[^A-Za-z0-9._-]", "_");
        String cleanedExt = ext.replaceAll("[^A-Za-z0-9.]", "");
        if (cleanedBase.isBlank()) {
            cleanedBase = "upload";
        }
        // 中文扩展名清洗后只剩点号，必须回落为 .pdf，否则云端识别不出类型。
        if (!cleanedExt.matches("\\.[A-Za-z0-9]{1,5}")) {
            cleanedExt = ".pdf";
        }
        return cleanedBase + cleanedExt;
    }

    // ------------------------------------------------------------------ 上传与传输

    /**
     * 上传文件字节到云端签名地址。
     *
     * <p>官方要求 PUT 不设置 Content-Type，这里直接使用 JDK HttpClient 的字节数组发布器，
     * 同时请求不带 Authorization。</p>
     */
    private void upload(String uploadUrl, byte[] content, String fileName) {
        URI uri = parseHttpUri(uploadUrl, "MinerU 上传链接非法");
        HttpRequest request = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofMillis(Math.max(60_000L, properties.getReadTimeout())))
            .PUT(HttpRequest.BodyPublishers.ofByteArray(content))
            .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ServiceException("上传文件到 MinerU 失败：" + fileName + "，" + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceException("上传文件到 MinerU 被中断：" + fileName);
        }
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return;
        }
        String body = response.body() == null ? "" : response.body();
        if (body.length() > 300) {
            body = body.substring(0, 300) + "...";
        }
        log.error("上传 MinerU 文件失败：file={}，status={}，body={}", fileName, status, body);
        throw new ServiceException("上传文件到 MinerU 失败（HTTP " + status + "）：" + fileName);
    }

    /**
     * 发送 API JSON 请求：网络异常、HTTP 5xx 与瞬态业务码短退避重试一次，其余不重试。
     *
     * <p>鉴权与参数错误不重试，避免无意义占用；POST 使用字节数组发布器带 Content-Length。</p>
     */
    private HttpResult sendJson(HttpRequest request, String errorMessage) {
        for (int attempt = 1; attempt <= 2; attempt++) {
            boolean last = attempt == 2;
            int status;
            String body;
            try {
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                status = response.statusCode();
                body = response.body() == null ? "" : response.body();
            } catch (IOException e) {
                if (!last) {
                    log.warn("{}：网络异常（第 {} 次），1 秒后重试：{}", errorMessage, attempt, e.getMessage());
                    pause(1000L);
                    continue;
                }
                throw new ServiceException(errorMessage + "：" + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new ServiceException(errorMessage + "被中断");
            }
            if (status >= 500 && !last) {
                log.warn("{}：云端 HTTP {}（第 {} 次），1 秒后重试", errorMessage, status, attempt);
                pause(1000L);
                continue;
            }
            if (status >= 200 && status < 300 && !last) {
                JsonNode node = readTreeQuietly(body);
                String code = node == null ? "" : node.path("code").asText("");
                if (isRetryableBusinessCode(code)) {
                    log.warn("{}：云端返回瞬态业务码 {}（第 {} 次），1 秒后重试", errorMessage, code, attempt);
                    pause(1000L);
                    continue;
                }
            }
            return new HttpResult(status, body);
        }
        throw new ServiceException(errorMessage + "：重试次数过多");
    }

    /** 把模型、语言、公式/表格开关与额外导出格式填进请求体。 */
    private void fillCommonOptions(ObjectNode body, String effectiveModel) {
        body.put("model_version", effectiveModel);
        body.put("language", properties.getLanguage());
        body.put("enable_formula", properties.isFormulaEnable());
        body.put("enable_table", properties.isTableEnable());
        List<String> extraFormats = allowedExtraFormats();
        // 文档明确：html 源文件（MinerU-HTML 模型）不支持额外导出格式。
        if (!extraFormats.isEmpty() && !"MinerU-HTML".equals(effectiveModel)) {
            ArrayNode formats = body.putArray("extra_formats");
            extraFormats.forEach(formats::add);
        }
    }

    /** 过滤出官方支持的额外导出格式（docx/html/latex），其余忽略并警告。 */
    private List<String> allowedExtraFormats() {
        if (properties.getExtraFormats() == null || properties.getExtraFormats().isEmpty()) {
            return List.of();
        }
        Set<String> result = new LinkedHashSet<>();
        for (String format : properties.getExtraFormats()) {
            if (format == null || format.isBlank()) {
                continue;
            }
            String normalized = format.trim().toLowerCase(Locale.ROOT);
            if (ALLOWED_EXTRA_FORMATS.contains(normalized)) {
                result.add(normalized);
            } else {
                log.warn("忽略不支持的额外导出格式：{}（仅支持 docx/html/latex）", format);
            }
        }
        return new ArrayList<>(result);
    }

    private byte[] serialize(String errorMessage, JsonNode body) {
        try {
            return objectMapper.writeValueAsBytes(body);
        } catch (Exception e) {
            throw new ServiceException(errorMessage + "：序列化请求失败，" + e.getMessage());
        }
    }

    /** 校验批量文件的数量、大小与内容，避免把必然失败的任务提交到云端。 */
    private void validateFiles(List<MineruFile> files) {
        if (files == null || files.isEmpty()) {
            throw new ServiceException("批量解析至少需要一个文件");
        }
        int max = Math.min(MAX_BATCH_FILES, Math.max(1, properties.getMaxBatchFiles()));
        if (files.size() > max) {
            throw new ServiceException("单次批量解析最多 " + max + " 个文件，当前 " + files.size()
                + " 个，请分批提交");
        }
        for (MineruFile file : files) {
            if (file == null || file.content() == null || file.content().length == 0) {
                throw new ServiceException("上传文件内容为空：" + (file == null ? "null" : file.name()));
            }
            long limit = effectiveMaxFileBytes();
            if (file.content().length > limit) {
                throw new ServiceException("文件超过大小上限：" + file.name()
                    + "（" + file.content().length + " 字节，上限 " + limit + " 字节）");
            }
        }
    }

    /** 单文件上限：配置只能比官方 200MB 更严格，避免配大了仍被云端拒绝。 */
    private long effectiveMaxFileBytes() {
        long configured = properties.getMaxFileSizeBytes();
        return configured <= 0 ? MAX_SOURCE_BYTES : Math.min(configured, MAX_SOURCE_BYTES);
    }

    /** 生成本批次内唯一的 ASCII 文件名（重名追加序号，保留扩展名）。 */
    private static List<String> uniqueNames(List<MineruFile> files) {
        List<String> names = new ArrayList<>();
        Set<String> used = new LinkedHashSet<>();
        for (MineruFile file : files) {
            String base = sanitizeFileName(file.name());
            String candidate = base;
            int seq = 2;
            while (used.contains(candidate)) {
                candidate = withSuffix(base, seq++);
            }
            used.add(candidate);
            names.add(candidate);
        }
        return names;
    }

    /** 在扩展名前插入序号：a.pdf → a_2.pdf。 */
    private static String withSuffix(String name, int seq) {
        int dot = name.lastIndexOf('.');
        return dot <= 0 ? name + "_" + seq : name.substring(0, dot) + "_" + seq + name.substring(dot);
    }

    private void ensureHttpOk(HttpResult result, String errorMessage) {
        if (result.status < 200 || result.status >= 300) {
            throw buildHttpException(errorMessage, result.status, result.body);
        }
    }

    private JsonNode parseJson(String errorMessage, HttpResult result) {
        JsonNode node = readTreeQuietly(result.body);
        if (node == null || node.isMissingNode()) {
            throw new ServiceException(errorMessage + "：响应不是合法 JSON（HTTP " + result.status + "）");
        }
        return node;
    }

    /** 校验云端业务码：0 为成功，其余抛带中文提示的异常，响应体保留在 detailMessage。 */
    private void checkCode(JsonNode response, String message) {
        String code = response.has("code") ? response.path("code").asText("").trim() : "";
        if ("0".equals(code)) {
            return;
        }
        String msg = response.path("msg").asText("");
        String traceId = response.path("trace_id").asText("");
        String hint = hintForCode(code);
        log.error("{}：code={}，msg={}，trace_id={}", message, code, msg, traceId);
        String detail = "MinerU 云端接口返回错误（code=" + (code.isEmpty() ? "unknown" : code) + "）："
            + (msg.isBlank() ? "未知错误" : msg)
            + (hint.isEmpty() ? "" : "；" + hint);
        throw new ServiceException(message + "：" + detail).setDetailMessage(response.toString());
    }

    /** 根据 HTTP 状态与响应体构造带业务码/中文提示的异常。 */
    private ServiceException buildHttpException(String message, int status, String body) {
        String code = extractCode(body);
        String msg = extractMsg(body);
        log.error("{}，status={}，code={}，msg={}", message, status, code, msg);
        StringBuilder sb = new StringBuilder(message).append("（HTTP ").append(status).append("）");
        if (status == 401 || status == 403) {
            sb.append("：Token 无效或无权限，请检查 mineru.token / 环境变量 MINERU_API_TOKEN");
        }
        if (!code.isEmpty() || !msg.isEmpty()) {
            sb.append("：");
            if (!code.isEmpty()) {
                sb.append("code=").append(code);
            }
            if (!msg.isEmpty()) {
                if (!code.isEmpty()) {
                    sb.append("，");
                }
                sb.append(msg);
            }
            String hint = hintForCode(code);
            if (!hint.isEmpty()) {
                sb.append("；").append(hint);
            }
        }
        return new ServiceException(sb.toString()).setDetailMessage(body == null ? "" : body);
    }

    /** 提取业务 code 或网关 msgCode；非 JSON 返回空串。 */
    private String extractCode(String body) {
        JsonNode node = readTreeQuietly(body);
        if (node == null) {
            return "";
        }
        for (String field : new String[]{"code", "msgCode"}) {
            JsonNode code = node.get(field);
            if (code != null && !code.isNull() && !code.isMissingNode()) {
                String value = code.asText("").trim();
                if (!value.isEmpty()) {
                    return value;
                }
            }
        }
        return "";
    }

    private String extractMsg(String body) {
        JsonNode node = readTreeQuietly(body);
        if (node == null) {
            return "";
        }
        for (String field : new String[]{"msg", "message", "error"}) {
            String value = node.path(field).asText("");
            if (!value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private JsonNode readTreeQuietly(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(body);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean isRetryableBusinessCode(String code) {
        return "-500".equals(code) || "-10001".equals(code) || "-60001".equals(code)
            || "-60007".equals(code) || "-60009".equals(code) || "-60010".equals(code)
            || "-60017".equals(code) || "-60020".equals(code) || "-60021".equals(code)
            || "-60022".equals(code);
    }

    private static boolean isTokenError(String code) {
        return "A0202".equalsIgnoreCase(code) || "A0211".equalsIgnoreCase(code)
            || "A0210".equalsIgnoreCase(code);
    }

    private static String hintForCode(String code) {
        return code == null || code.isBlank() ? "" : ERROR_HINTS.getOrDefault(code, "");
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void requireToken() {
        if (token.isEmpty()) {
            throw new ServiceException("未配置 MinerU API Token：请在配置项 mineru.token 或环境变量 MINERU_API_TOKEN 中填写");
        }
    }

    private static String resolveModelVersion(String requested, String effectiveDefault) {
        return requested == null || requested.isBlank()
            ? effectiveDefault
            : normalizeModelVersion(requested, effectiveDefault);
    }

    private static String encodePathSegment(String value) {
        StringBuilder sb = new StringBuilder();
        for (byte b : (value == null ? "" : value).getBytes(StandardCharsets.UTF_8)) {
            int c = b & 0xff;
            if (c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9'
                || c == '-' || c == '_' || c == '.' || c == '~') {
                sb.append((char) c);
            } else {
                sb.append('%').append(String.format("%02X", c));
            }
        }
        return sb.toString();
    }

    private static String normalizeApiBase(String baseUrl) {
        String base = baseUrl == null ? "" : baseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.isEmpty()) {
            base = "https://mineru.net";
        }
        URI uri;
        try {
            uri = URI.create(base);
        } catch (IllegalArgumentException e) {
            throw new ServiceException("MinerU 地址非法：" + e.getMessage());
        }
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
            || uri.getHost() == null) {
            throw new ServiceException("MinerU 地址非法：仅支持 http/https 地址");
        }
        return base.toLowerCase(Locale.ROOT).endsWith(API_PREFIX) ? base : base + API_PREFIX;
    }

    private static URI parseHttpUri(String rawUrl, String message) {
        URI uri;
        try {
            uri = URI.create(rawUrl == null ? "" : rawUrl.trim());
        } catch (IllegalArgumentException e) {
            throw new ServiceException(message + "：" + e.getMessage());
        }
        if (uri.getHost() == null || uri.getHost().isBlank()
            || !("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) {
            throw new ServiceException(message + "：仅支持 http/https 地址");
        }
        return uri;
    }

    /** 云端传输结果（不含 HTTP 头与连接信息）。 */
    private record HttpResult(int status, String body) {
    }
}
