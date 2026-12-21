package cn.axdxa.common.mineru.model;

import java.util.Map;
import java.util.Optional;

/**
 * MinerU 解析结果（结果 ZIP 解包后的文件集合）。
 *
 * <p>云端 v4 产物：{@code full.md}（Markdown 全文）、{@code layout.json}（版面结构）、
 * {@code *_content_list.json} / {@code *_content_list_v2.json}（阅读顺序块）、
 * {@code *_model.json}、{@code images/} 等。产物名带前缀或层级，调用方应按类型查找，
 * 不要硬编码完整文件名。</p>
 *
 * @param taskId 云端批量任务号 {@code batch_id}
 * @param files  产物相对路径 → 文件字节
 * @author axdxa
 */
public record MineruParseResult(String taskId, Map<String, byte[]> files) {

    /** 云端版面结构文件的约定名称 */
    public static final String LAYOUT_JSON = "layout.json";

    /**
     * 获取指定后缀的文件内容（取排序后的第一个匹配项）。
     *
     * @param suffix 不区分大小写的后缀，如 {@code .md}
     * @return 文件内容；不存在时为 null
     */
    public byte[] findFirst(String suffix) {
        String key = suffix == null ? "" : suffix.toLowerCase(java.util.Locale.ROOT);
        return files.entrySet().stream()
            .filter(e -> e.getKey().toLowerCase(java.util.Locale.ROOT).endsWith(key))
            .sorted(Map.Entry.comparingByKey())
            .map(Map.Entry::getValue)
            .findFirst()
            .orElse(null);
    }

    /**
     * 获取 Markdown 全文（优先 {@code full.md}）。
     *
     * @return 字节；不存在时为 null
     */
    public byte[] findMarkdown() {
        String preferred = files.keySet().stream()
            .filter(k -> k.replace('\\', '/').equalsIgnoreCase("full.md"))
            .sorted()
            .findFirst()
            .orElse(null);
        return preferred == null ? findFirst(".md") : files.get(preferred);
    }

    /**
     * 按相对路径包含的关键字查找文件内容。
     *
     * @param keyword 不区分大小写，如 {@code content_list_v2}
     * @return 第一个命中的内容；不存在时为 null
     */
    public byte[] findContaining(String keyword) {
        return findNameContaining(keyword).map(files::get).orElse(null);
    }

    /**
     * 按关键字查找文件名，用于界面展示与排查。
     *
     * @param keyword 不区分大小写
     * @return 排序后的第一个文件名
     */
    public Optional<String> findNameContaining(String keyword) {
        String key = keyword == null ? "" : keyword.toLowerCase(java.util.Locale.ROOT);
        return files.keySet().stream()
            .filter(k -> k.toLowerCase(java.util.Locale.ROOT).contains(key))
            .sorted()
            .findFirst();
    }

    /**
     * 获取版面结构 JSON（{@code layout.json} 或旧版 {@code *_middle.json}）。
     *
     * @return 文件内容；不存在时为 null
     */
    public byte[] findLayoutJson() {
        byte[] layout = findContaining(LAYOUT_JSON);
        return layout != null ? layout : findContaining("_middle.json");
    }

    /**
     * 是否包含版面结构；缺失时仍可读取全文，但依赖版面/坐标的业务应视为结果不完整。
     *
     * @return 是否包含 {@code layout.json} 或 {@code *_middle.json}
     */
    public boolean hasLayoutJson() {
        return findLayoutJson() != null;
    }
}
