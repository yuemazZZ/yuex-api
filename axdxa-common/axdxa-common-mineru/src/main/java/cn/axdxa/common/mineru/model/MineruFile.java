package cn.axdxa.common.mineru.model;

/**
 * 待解析的本机文件（文件名 + 内容）。
 *
 * <p>文件名只用于云端识别类型，提交前会被清洗为 ASCII 并补全扩展名；
 * 同一批次内重名会自动追加序号。</p>
 *
 * @param name    原始文件名（建议带扩展名）
 * @param content 文件字节
 * @author axdxa
 */
public record MineruFile(String name, byte[] content) {
}
