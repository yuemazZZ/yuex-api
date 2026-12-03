package cn.yuex.biz.oss;

import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.IdUtil;
import cn.yuex.common.core.utils.StringUtils;
import cn.yuex.common.excel.core.ExcelImageUploader;
import cn.yuex.system.service.ISysOssService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * OSS 存图器
 *
 * <p>导入侧 {@link ExcelImageUploader} 实现：把 Excel 单元格里读到的图片上传到 OSS，返回
 * ossId 字符串，由 {@link cn.yuex.common.excel.core.ExcelImageImportListener} 写回导入对象的
 * 图片字段。与导出侧的 {@link OssImageResolver} 一存一取，成对使用。</p>
 *
 * <p>与导出侧「单张读失败只留空」的容错策略相反，这里<b>上传失败直接抛异常</b>：导入丢一张
 * 身份证照片是静默的数据损失，宁可让该行导入失败并出现在失败提示里。</p>
 *
 * <p>同时实现了 {@link ExcelImageUploader#rollback}：图片上传发生在校验与落库之前，
 * 行导入失败（校验不通过、落库报错）时由监听器回调，把刚上传的 OSS 对象删掉，避免留下
 * 无人引用的孤儿文件。</p>
 *
 * @author yuex
 * @see OssImageResolver
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OssImageUploader implements ExcelImageUploader {

    /** 图片内容类型（身份证照片由前端拍照或扫描上传，统一按 jpeg 记录） */
    private static final String IMAGE_CONTENT_TYPE = "image/jpeg";

    /** 文件服务（上传图片） */
    private final ISysOssService ossService;

    /**
     * 上传图片并返回 ossId
     *
     * <p>文件名为「字段名 + 雪花 ID + .jpg」：既便于在文件管理里回溯是从哪个图片列导进来的，
     * 也天然不重名。OSS 后端按 contentType 识别实际类型，扩展名与实际格式不一致不影响存储。</p>
     */
    @Override
    public String upload(String fieldName, byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        String filename = fieldName + "_" + IdUtil.fastSimpleUUID() + ".jpg";
        MultipartFile file = new ByteArrayMultipartFile(bytes, filename, IMAGE_CONTENT_TYPE);
        return ossService.upload(file).getOssId().toString();
    }

    /**
     * 回滚本行已上传的图片：删掉 {@link #upload} 刚存出来的 OSS 文件
     *
     * <p>字段值按英文逗号拆分（{@code biz_contractor_user.id_card_front} 等列的注释允许多个 ossId
     * 逗号分隔），逐个删。不是纯数字的段落跳过并记 warn —— 那说明该值不是 ossId（如外部 URL），
     * 本来就不归这里管，没必要让整行回滚失败。</p>
     *
     * <p>{@code isValid} 传 false：这些文件是本次导入刚生成的，不存在「被谁引用着不能删」的情况，
     * 无需业务校验。</p>
     */
    @Override
    public void rollback(String fieldName, String value) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        List<Long> ossIds = new ArrayList<>();
        for (String part : value.split(",")) {
            Long ossId = Convert.toLong(part.trim(), null);
            if (ossId == null) {
                log.warn("导入回滚：图片列 {} 的值不是 OSS ID，跳过该段: {}", fieldName, part);
                continue;
            }
            ossIds.add(ossId);
        }
        if (ossIds.isEmpty()) {
            return;
        }
        ossService.deleteWithValidByIds(ossIds, false);
        log.info("导入回滚：已删除图片列 {} 的 OSS 对象 {}", fieldName, ossIds);
    }

    /**
     * 简易 byte[] → {@link MultipartFile} 适配器，仅用于导入场景下的图片上传
     *
     * <p>OSS Service 的入参固定为 {@link MultipartFile}，但 POI 读出来的只有字节，这里包一层
     * 薄壳适配，避免为了上传而把图片落到临时文件。</p>
     */
    private static final class ByteArrayMultipartFile implements MultipartFile {
        private final byte[] bytes;
        private final String filename;
        private final String contentType;

        ByteArrayMultipartFile(byte[] bytes, String filename, String contentType) {
            this.bytes = bytes;
            this.filename = filename;
            this.contentType = contentType;
        }

        @Override
        public String getName() { return "file"; }
        @Override
        public String getOriginalFilename() { return filename; }
        @Override
        public String getContentType() { return contentType; }
        @Override
        public boolean isEmpty() { return bytes == null || bytes.length == 0; }
        @Override
        public long getSize() { return bytes.length; }
        @Override
        public byte[] getBytes() { return bytes; }
        @Override
        public InputStream getInputStream() { return new ByteArrayInputStream(bytes); }
        @Override
        public void transferTo(File dest) throws IOException {
            Files.write(dest.toPath(), bytes);
        }
    }
}
