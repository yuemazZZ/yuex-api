package cn.axdxa.common.excel.core;

import java.util.List;

/**
 * Excel 图片列取值器
 *
 * <p>{@link cn.axdxa.common.excel.annotation.ExcelImage} 标注的字段，其原始值由本接口解析为
 * 图片字节；返回 {@code null} 或空数组时该单元格留空。</p>
 *
 * <p>一个字段存多张图（如逗号分隔的多个 OSS ID）时实现 {@link #resolveAll(String)}：返回几张
 * 就按 {@link cn.axdxa.common.excel.annotation.ExcelImage#columns()} 横向排几张（一行排满再换行，
 * 行高按行数放大）；只实现 {@link #resolve(String)} 的话默认只画第一张。</p>
 *
 * <p>与导入侧的 {@link ExcelImageImportListener} 对称：excel 模块只负责「把图片画进单元格」，
 * 图片来源由业务方实现本接口决定（OSS、本地文件、HTTP URL 等），excel 模块不依赖任何存储。</p>
 *
 * <p>实现方需自行保证不抛异常 —— 导出过程中单个字段解析失败不应该让整份导出中断，
 * 建议内部捕获后记日志并返回 {@code null}；否则异常会沿 POI 写出链路冒到接口上。</p>
 *
 * @author axdxa
 * @see cn.axdxa.common.excel.handler.ExcelImageWriteHandler
 */
@FunctionalInterface
public interface ExcelImageResolver {

    /**
     * 把字段原始值解析为图片字节
     *
     * @param value 字段原始值（如 OSS ID、图片 URL）
     * @return 图片字节；无图或解析失败返回 null
     */
    byte[] resolve(String value);

    /**
     * 把字段原始值解析为多张图片（横向排列）
     *
     * <p>默认实现只返回 {@link #resolve(String)} 的那一张；字段里存多张图（如逗号分隔的多个 OSS ID）
     * 的取值器覆写本方法返回全部图片。按 {@code @ExcelImage(columns = n)} 一行排 n 张，排满换行，
     * 行高按行数放大。</p>
     *
     * @param value 字段原始值（如 OSS ID、图片 URL）
     * @return 图片字节列表；无图时返回空列表（不要返回 null）
     */
    default List<byte[]> resolveAll(String value) {
        byte[] image = resolve(value);
        return image == null || image.length == 0 ? List.of() : List.of(image);
    }
}
