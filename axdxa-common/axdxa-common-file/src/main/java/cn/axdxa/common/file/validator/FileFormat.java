package cn.axdxa.common.file.validator;

import java.util.List;
import java.util.Set;

/**
 * 支持的扩展名、标准 MIME 和内容核验方式。
 *
 * @author axdxa
 */
enum FileFormat {
    /** JPEG 图片。 */
    JPG("image/jpeg", Set.of("image/jpeg"), FileKind.RASTER, Set.of("jpg", "jpeg")),
    /** PNG 图片。 */
    PNG("image/png", Set.of("image/png"), FileKind.RASTER, Set.of("png")),
    /** GIF 图片。 */
    GIF("image/gif", Set.of("image/gif"), FileKind.RASTER, Set.of("gif")),
    /** Windows 位图。 */
    BMP("image/bmp", Set.of("image/bmp", "image/x-ms-bmp"), FileKind.RASTER, Set.of("bmp")),
    /** PDF 文档。 */
    PDF("application/pdf", Set.of("application/pdf"), FileKind.PDF, Set.of("pdf")),
    /** 纯文本；拒绝明显可执行的标记语言。 */
    TXT("text/plain", Set.of(), FileKind.TEXT, Set.of("txt")),
    /** ZIP 归档。 */
    ZIP("application/zip", Set.of("application/zip", "application/x-zip-compressed"), FileKind.ZIP, Set.of("zip")),
    /** Word 97-2003 复合文档，内核仅能识别 OLE2 容器。 */
    DOC("application/msword", Set.of("application/msword", "application/x-tika-msoffice"), FileKind.OLE, Set.of("doc")),
    /** Word OOXML，按包目录区分真实文档。 */
    DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        Set.of("application/x-tika-ooxml", "application/x-tika-ooxml-protected"), FileKind.OOXML, Set.of("docx")),
    /** Excel 97-2003 复合文档，内核仅能识别 OLE2 容器。 */
    XLS("application/vnd.ms-excel", Set.of("application/vnd.ms-excel", "application/x-tika-msoffice"), FileKind.OLE, Set.of("xls")),
    /** Excel OOXML 工作簿，按包目录区分。 */
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        Set.of("application/x-tika-ooxml", "application/x-tika-ooxml-protected"), FileKind.OOXML, Set.of("xlsx")),
    /** PowerPoint 97-2003 复合文档，内核仅能识别 OLE2 容器。 */
    PPT("application/vnd.ms-powerpoint", Set.of("application/vnd.ms-powerpoint", "application/x-tika-msoffice"), FileKind.OLE, Set.of("ppt")),
    /** PowerPoint OOXML 演示文稿，按包目录区分。 */
    PPTX("application/vnd.openxmlformats-officedocument.presentationml.presentation",
        Set.of("application/x-tika-ooxml", "application/x-tika-ooxml-protected"), FileKind.OOXML, Set.of("pptx")),
    /** 国标版式文档，内核只识别到 ZIP 容器，需核对 OFD 根条目。 */
    OFD("application/ofd", Set.of(), FileKind.OOXML, Set.of("ofd")),
    /** RAR 归档。 */
    RAR("application/vnd.rar", Set.of("application/vnd.rar", "application/x-rar-compressed", "application/x-rar"), FileKind.MEDIA, Set.of("rar")),
    /** GZIP 压缩流。 */
    GZ("application/gzip", Set.of("application/gzip", "application/x-gzip"), FileKind.MEDIA, Set.of("gz")),
    /** BZIP2 压缩流。 */
    BZ2("application/x-bzip2", Set.of("application/x-bzip2"), FileKind.MEDIA, Set.of("bz2")),
    /** MP4 视频容器。 */
    MP4("video/mp4", Set.of("video/mp4"), FileKind.MEDIA, Set.of("mp4")),
    /** AVI 视频容器。 */
    AVI("video/x-msvideo", Set.of("video/x-msvideo"), FileKind.MEDIA, Set.of("avi")),
    /** RealMedia 视频容器。 */
    RMVB("application/vnd.rn-realmedia",
        Set.of("application/vnd.rn-realmedia", "application/vnd.rn-realmedia-vbr", "video/x-pn-realvideo", "video/vnd.rn-realvideo"),
        FileKind.MEDIA, Set.of("rmvb"));

    /** 通过校验后用于存储和下载的标准 MIME。 */
    private final String canonicalMime;

    /** Tika 识别结果允许命中的 MIME 集合。 */
    private final Set<String> recognizedMimes;

    /** 内容核验方式。 */
    private final FileKind kind;

    /** 该格式允许的扩展名（不含点）。 */
    final Set<String> extensions;

    /**
     * 声明一种可接受格式。
     *
     * @param canonicalMime 规范 MIME
     * @param recognizedMimes Tika 应识别出的 MIME 集合
     * @param kind 内容核验方式
     * @param extensions 允许扩展名
     */
    FileFormat(String canonicalMime, Set<String> recognizedMimes, FileKind kind, Set<String> extensions) {
        this.canonicalMime = canonicalMime;
        this.recognizedMimes = recognizedMimes;
        this.kind = kind;
        this.extensions = extensions;
    }

    /** @return 标准存储 MIME */
    String canonicalMime() {
        return canonicalMime;
    }

    /** @return 内容核验方式 */
    FileKind kind() {
        return kind;
    }

    /**
     * 判断 Tika 识别到的 MIME 是否在该格式允许范围内。
     *
     * @param detectedMime 规范化的小写 MIME
     * @return 是否匹配
     */
    boolean accepts(String detectedMime) {
        return recognizedMimes.contains(detectedMime);
    }

    /**
     * 根据扩展名查找受支持格式。
     *
     * @param extension 小写无点扩展名
     * @return 对应格式，不支持时返回 null
     */
    static FileFormat ofExtension(String extension) {
        for (FileFormat format : values()) {
            if (format.extensions.contains(extension)) {
                return format;
            }
        }
        return null;
    }

    /** 内容核验方式。 */
    enum FileKind {
        /** 魔数 + Tika 类型互相印证。 */
        RASTER,
        /** PDF 文件头 + Tika 类型。 */
        PDF,
        /** 文本内容检查。 */
        TEXT,
        /** ZIP 归档。 */
        ZIP,
        /** OOXML / OFD 包目录检查。 */
        OOXML,
        /** OLE2 复合文档，仅能确认容器层。 */
        OLE,
        /** 音视频等容器，按 Tika 类型判断。 */
        MEDIA
    }

    /**
     * OOXML / OFD 每个格式必须存在的包内条目。
     *
     * @return 必要的包内条目名称
     */
    List<String> requiredEntries() {
        return switch (this) {
            case DOCX -> List.of("[Content_Types].xml", "word/document.xml");
            case XLSX -> List.of("[Content_Types].xml", "xl/workbook.xml");
            case PPTX -> List.of("[Content_Types].xml", "ppt/presentation.xml");
            case OFD -> List.of("OFD.xml");
            default -> List.of();
        };
    }
}
