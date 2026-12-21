package cn.axdxa.biz.oss;

import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.excel.core.ExcelImageResolver;
import cn.axdxa.system.service.ISysOssService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于 OSS 的 Excel 图片列取值器
 *
 * <p>把 {@link cn.axdxa.common.excel.annotation.ExcelImage} 标注字段里的 OSS ID 取出文件字节，
 * 交给 {@link cn.axdxa.common.excel.handler.ExcelImageWriteHandler} 画进单元格。凡是以
 * 「OSS ID（单个或英文逗号分隔）存图片」的字段导出成图片，都可以复用本 Bean。</p>
 *
 * @author axdxa
 * @see cn.axdxa.common.excel.core.ExcelImageResolver
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OssImageResolver implements ExcelImageResolver {

    /** 文件服务（读取文件字节） */
    private final ISysOssService ossService;

    /**
     * OSS ID → 图片字节
     *
     * <p>字段可能存多个 OSS ID（英文逗号分隔），这里只取第一张；导出走
     * {@link #resolveAll(String)} 才会把多张都取出来。</p>
     *
     * @param value 字段原始值（OSS ID，或逗号分隔的多个 OSS ID）
     * @return 图片字节；无值或解析不到返回 null
     */
    @Override
    public byte[] resolve(String value) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        String[] parts = StringUtils.split(value, StringUtils.SEPARATOR);
        if (parts == null || parts.length == 0 || StringUtils.isBlank(parts[0])) {
            return null;
        }
        return readBytes(parts[0]);
    }

    /**
     * 逗号分隔的 OSS ID → 全部图片字节
     *
     * <p>导出一个字段存多张照片（如隐患现场照片）时由 {@code ExcelImageWriteHandler} 调用，
     * 取到的几张在同一个单元格里纵向排列；某一张读不出来只跳过它，不影响同格的其它照片。</p>
     *
     * @param value 字段原始值（逗号分隔的多个 OSS ID）
     * @return 图片字节列表；无有效 ID 时返回空列表
     */
    @Override
    public List<byte[]> resolveAll(String value) {
        if (StringUtils.isBlank(value)) {
            return List.of();
        }
        String[] parts = StringUtils.split(value, StringUtils.SEPARATOR);
        if (parts == null) {
            return List.of();
        }
        List<byte[]> images = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (StringUtils.isBlank(part)) {
                continue;
            }
            byte[] image = readBytes(part.trim());
            if (image != null && image.length > 0) {
                images.add(image);
            }
        }
        return images;
    }

    /**
     * 按 OSS ID 读出文件字节
     *
     * <p>单张图读不出来（文件被删、OSS 不可达）不该让整份导出失败：记日志后返回 null，
     * 由 {@code ExcelImageWriteHandler} 跳过这一张（单元格里没有其它图时留空），其余行照常导出。</p>
     *
     * @param ossId OSS ID 字符串
     * @return 图片字节；解析或读取失败返回 null
     */
    private byte[] readBytes(String ossId) {
        try {
            return ossService.readBytes(Long.valueOf(ossId));
        } catch (Exception e) {
            log.warn("导出读取图片失败，ossId={}，该单元格留空", ossId, e);
            return null;
        }
    }
}
