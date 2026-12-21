package cn.axdxa.common.mineru.model;

/**
 * 远程文件解析入口（文件已在 OSS/CDN 等可公网访问的位置时使用）。
 *
 * <p>URL 模式不在本地读取字节，适合文件已经入库的场景；云端会自行下载，
 * 因此要求链接在解析期间可访问，且 github、aws 等国外域名可能超时。</p>
 *
 * @param url     文件链接（http/https）
 * @param dataId  业务数据 ID（可选，字母数字下划线短划点号，≤128）
 * @param fileName 文件名（可选，不能从 URL 推断扩展名时提供）
 * @author axdxa
 */
public record MineruUrl(String url, String dataId, String fileName) {
}
