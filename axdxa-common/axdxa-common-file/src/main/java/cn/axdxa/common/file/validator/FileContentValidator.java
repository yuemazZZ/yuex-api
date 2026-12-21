package cn.axdxa.common.file.validator;

import cn.axdxa.common.core.utils.file.FileUtils;
import cn.axdxa.common.file.config.FileValidationProperties;
import org.apache.tika.Tika;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 上传文件内容校验：用 Tika 识别真实类型，再结合扩展名、魔数、ZIP 包目录决定是否接受。
 *
 * <p>支持图片（jpg/jpeg、png、gif、bmp）、PDF、TXT、OFD、Office（doc/docx、xls/xlsx、ppt/pptx）
 * 和常见压缩包与音视频。Tika 只加载 tika-core，不执行文档宏或解析正文；旧版 Office（OLE2）
 * 只能确认到容器层，无法区分 doc/xls/ppt 子类型。该校验不做病毒扫描和内容消毒，
 * 也不负责清理 PDF 脚本；调用前应有文件大小限制。</p>
 *
 * @author axdxa
 */
public class FileContentValidator {

    /** 通过校验的图片、PDF 等文件头魔数。 */
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
    /** JPEG 魔数。 */
    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    /** GIF 魔数。 */
    private static final byte[] GIF_MAGIC = {'G', 'I', 'F', '8'};
    /** BMP 魔数。 */
    private static final byte[] BMP_MAGIC = {'B', 'M'};
    /** PDF 魔数。 */
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    /** ZIP 本地文件头魔数。 */
    private static final byte[] ZIP_MAGIC = {'P', 'K', 3, 4};
    /** 空 ZIP 结束记录魔数。 */
    private static final byte[] ZIP_EMPTY_MAGIC = {'P', 'K', 5, 6};
    /** OLE2 复合文档魔数。 */
    private static final byte[] OLE_MAGIC = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0,
        (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1};
    /** ZIP 目录检查时最多读取的条目数，防止异常归档消耗资源。 */
    private static final int MAX_ZIP_ENTRIES = 10_000;

    /** 校验策略配置。 */
    private final FileValidationProperties properties;

    /** Tika 类型检测器，只识别文件类型，不依赖 Spring 容器。 */
    private final Tika tika = new Tika();

    /**
     * 创建校验器。
     *
     * @param properties 校验策略配置
     */
    public FileContentValidator(FileValidationProperties properties) {
        this.properties = properties;
    }

    /**
     * 校验上传对象，不修改调用者的上传流可见状态。
     *
     * @param file 待校验上传对象
     * @return 通过校验的类型信息
     * @throws IOException 文件读取失败
     * @throws FileValidationException 扩展名、真实内容或文档结构不符合规则
     */
    public FileValidationResult validate(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw reject("file.validation.empty");
        }
        try (InputStream source = file.getInputStream()) {
            return validateStream(source, file.getOriginalFilename(), true);
        }
    }

    /**
     * 校验上传流及文件名，会从当前位置读取到末尾，但不关闭调用者的流。
     *
     * @param source 可读取的上传内容
     * @param fileName 客户端提供的文件名，仅取末尾扩展名
     * @return 通过校验的类型信息
     * @throws IOException 文件读取失败
     * @throws FileValidationException 校验拒绝
     */
    public FileValidationResult validate(InputStream source, String fileName) throws IOException {
        return validateStream(source, fileName, false);
    }

    /**
     * 校验本地文件，供内部任务和导入服务复用。
     *
     * @param file 本地文件
     * @param fileName 用于校验扩展名的名称，必须和文件内容独立
     * @return 通过校验的类型信息
     * @throws IOException 文件读取失败
     * @throws FileValidationException 校验拒绝或文件为空
     */
    public FileValidationResult validate(File file, String fileName) throws IOException {
        return validateFile(file, fileName, new String[0]);
    }

    /**
     * 校验字节数组，供 Excel 导入等仅有二进制数据且没有上传对象的场景使用。
     *
     * @param bytes 实际存储字节
     * @param fileName 文件名称
     * @param allowedExtensions 本次入口的扩展名集合，空时按全局策略
     * @return 可信类型及结构信息
     * @throws IOException 文件读取失败
     */
    public FileValidationResult validate(byte[] bytes, String fileName, String... allowedExtensions) throws IOException {
        if (bytes == null || bytes.length == 0) {
            throw reject("file.validation.empty");
        }
        Path temp = createTempFile();
        try {
            Files.write(temp, bytes);
            return validateFile(temp.toFile(), fileName, allowedExtensions);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * 使用本次入口的业务约束，在公共格式校验后再次校验扩展名。
     *
     * @param source 可读取的输入流
     * @param fileName 文件名称
     * @param allowedExtensions 本次入口的扩展名集合
     * @return 通过校验的类型信息
     * @throws IOException 读取失败
     */
    public FileValidationResult validateUpload(InputStream source, String fileName, String... allowedExtensions) throws IOException {
        if (source == null) {
            throw reject("file.validation.empty");
        }
        Path temp = createTempFile();
        try {
            Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING);
            return validateFile(temp.toFile(), fileName, allowedExtensions);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * 校验输入流，可由业务入口先限制扩展名再做原有解析。调用方负责流生命周期。
     *
     * @param source 任意形式的输入流，可重复读取的流优先
     * @param fileName 文件名，只用于扩展名匹配
     * @param closeSource 是否在校验结束时关闭源流；为 false 时读取到末尾但不关闭
     * @return 通过校验的类型信息
     * @throws IOException 文件读取失败
     * @throws FileValidationException 校验拒绝
     */
    public FileValidationResult validateStream(InputStream source, String fileName, boolean closeSource) throws IOException {
        if (source == null) {
            throw reject("file.validation.empty");
        }
        if (closeSource) {
            try (InputStream input = source) {
                return validateUpload(input, fileName);
            }
        }
        return validateUpload(source, fileName);
    }

    /** 校验已落盘文件：先核对扩展名，再用 Tika 识别真实类型并做格式特定的内容核验。 */
    private FileValidationResult validateFile(File file, String fileName, String... localAllowed) throws IOException {
        if (file == null || !file.isFile()) {
            throw reject("file.validation.empty");
        }
        String extension = checkExtension(fileName, localAllowed);
        FileFormat format = FileFormat.ofExtension(extension);
        long size = file.length();
        if (size == 0) {
            throw reject("file.validation.empty");
        }
        byte[] header = readHeader(file);
        String detected = normalizeMime(tika.detect(file));
        switch (format.kind()) {
            case RASTER -> {
                if (!hasMagic(header, format) || !format.accepts(detected)) {
                    throw reject("file.validation.type");
                }
            }
            case PDF -> {
                if (!startsWith(header, PDF_MAGIC) || !format.accepts(detected)) {
                    throw reject("file.validation.type");
                }
            }
            case TEXT -> checkPlainText(file, detected);
            case ZIP -> {
                if (!isZipMagic(header) || !format.accepts(detected) || !validZip(file, format)) {
                    throw reject("file.validation.type");
                }
            }
            case OOXML -> {
                // Tika Core 对 docx/xlsx/pptx 通常只识别到 ZIP；必须核对实际包目录才能确认子类型。
                if (!isZipMagic(header) || !validZip(file, format)) {
                    throw reject("file.validation.type");
                }
            }
            case OLE -> {
                if (!startsWith(header, OLE_MAGIC) || !format.accepts(detected)) {
                    throw reject("file.validation.type");
                }
            }
            case MEDIA -> {
                if (!format.accepts(detected)) {
                    throw reject("file.validation.type");
                }
            }
            default -> throw reject("file.validation.type");
        }
        return new FileValidationResult(extension, format.canonicalMime(), size);
    }

    /** 扩展名需同时在全局配置和本次入口的允许集合内；入口只能收窄不能放宽。 */
    private String checkExtension(String fileName, String... localAllowed) {
        if (fileName == null || fileName.isBlank()) {
            throw reject("file.validation.extension");
        }
        String extension = FileUtils.extName(fileName).toLowerCase(Locale.ROOT);
        if (FileFormat.ofExtension(extension) == null) {
            throw reject("file.validation.extension", extension);
        }
        List<String> configured = properties.normalizedAllowedExtensions();
        if (!configured.isEmpty() && !configured.contains(extension)) {
            throw reject("file.validation.extension", extension);
        }
        if (localAllowed.length > 0) {
            boolean matched = false;
            for (String allowed : localAllowed) {
                if (normalizeExtension(allowed).equals(extension)) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                throw reject("file.validation.extension", extension);
            }
        }
        return extension;
    }

    /** 规范化调用方传入的扩展名，兼容带点、大小写和空白。 */
    private static String normalizeExtension(String value) {
        if (value == null) {
            return "";
        }
        String normalized = value.strip().toLowerCase(Locale.ROOT);
        return normalized.startsWith(".") ? normalized.substring(1) : normalized;
    }

    /** 文本：拒绝 NUL 控制字符和明显可执行的 HTML/SVG/XML 标记。 */
    private static void checkPlainText(File file, String detected) throws IOException {
        if (!detected.equals("text/plain") && !detected.equals("text/x-robots")) {
            throw reject("file.validation.type");
        }
        if (file.length() > 2 * 1024 * 1024) {
            throw reject("file.validation.type");
        }
        byte[] bytes = Files.readAllBytes(file.toPath());
        for (byte value : bytes) {
            if (value == 0) {
                throw reject("file.validation.type");
            }
        }
        int offset = bytes.length >= 3 && bytes[0] == (byte) 0xEF && bytes[1] == (byte) 0xBB && bytes[2] == (byte) 0xBF ? 3 : 0;
        while (offset < bytes.length && isTextWhitespace(bytes[offset])) {
            offset++;
        }
        if (startsWithIgnoreCase(bytes, offset, "<?xml") || startsWithIgnoreCase(bytes, offset, "<svg")
            || startsWithIgnoreCase(bytes, offset, "<!doctype svg") || startsWithIgnoreCase(bytes, offset, "<![cdata[")
            || startsWithElement(bytes, offset, "html") || startsWithElement(bytes, offset, "head")
            || startsWithElement(bytes, offset, "body") || startsWithElement(bytes, offset, "script")
            || startsWithElement(bytes, offset, "svg")) {
            throw reject("file.validation.type");
        }
    }

    /** 核对图片和 PDF 的文件头魔数。 */
    private static boolean hasMagic(byte[] header, FileFormat format) {
        return switch (format) {
            case PNG -> startsWith(header, PNG_MAGIC);
            case JPG -> startsWith(header, JPEG_MAGIC);
            case GIF -> startsWith(header, GIF_MAGIC);
            case BMP -> startsWith(header, BMP_MAGIC);
            default -> false;
        };
    }

    /** 读取文件前 8 字节用于魔数检查。 */
    private static byte[] readHeader(File file) throws IOException {
        try (InputStream input = Files.newInputStream(file.toPath())) {
            return input.readNBytes(8);
        }
    }

    /** 是否为 ZIP 本地文件头或空 ZIP 结束记录。 */
    private static boolean isZipMagic(byte[] header) {
        return startsWith(header, ZIP_MAGIC) || startsWith(header, ZIP_EMPTY_MAGIC);
    }

    /** 读取 ZIP 目录并确认必要文档条目存在；普通 ZIP 只需能正常打开。 */
    private static boolean validZip(File file, FileFormat format) throws IOException {
        List<String> required = format.requiredEntries();
        try (ZipFile zip = new ZipFile(file)) {
            Set<String> names = zip.stream()
                .limit(MAX_ZIP_ENTRIES + 1L)
                .map(ZipEntry::getName)
                .collect(Collectors.toSet());
            if (names.size() > MAX_ZIP_ENTRIES) {
                return false;
            }
            // OFD 标准在根目录放置 OFD.xml。
            if (format == FileFormat.OFD) {
                return names.contains("OFD.xml");
            }
            return names.containsAll(required);
        } catch (IOException e) {
            return false;
        }
    }

    /** 去掉参数并转小写，方便与格式表比较。 */
    private static String normalizeMime(String detected) {
        if (detected == null) {
            return "application/octet-stream";
        }
        int semicolon = detected.indexOf(';');
        String base = semicolon >= 0 ? detected.substring(0, semicolon) : detected;
        return base.strip().toLowerCase(Locale.ROOT);
    }

    /** 判断字节数组是否以给定魔数开头。 */
    private static boolean startsWith(byte[] source, byte[] prefix) {
        if (source.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (source[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    /** 跳过文本前导空白，避免用换行绕过标记语言检查。 */
    private static boolean isTextWhitespace(byte value) {
        return value == ' ' || value == '\t' || value == '\n' || value == '\r' || value == '\f';
    }

    /** 忽略大小写比较 ASCII 前缀。 */
    private static boolean startsWithIgnoreCase(byte[] bytes, int offset, String prefix) {
        if (offset + prefix.length() > bytes.length) {
            return false;
        }
        for (int i = 0; i < prefix.length(); i++) {
            if (Character.toLowerCase((char) bytes[offset + i]) != prefix.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    /** 匹配 HTML、SVG、脚本等元素的开始标签，包括带命名空间前缀的写法。 */
    private static boolean startsWithElement(byte[] bytes, int offset, String name) {
        if (offset >= bytes.length || bytes[offset] != '<') {
            return false;
        }
        int start = offset + 1;
        if (startsWithIgnoreCase(bytes, start, name) && isTagSeparator(bytes, start + name.length())) {
            return true;
        }
        for (int i = start; i < bytes.length && i < start + 32; i++) {
            if (bytes[i] == '>') {
                return false;
            }
            if (bytes[i] == ':') {
                return startsWithIgnoreCase(bytes, i + 1, name) && isTagSeparator(bytes, i + 1 + name.length());
            }
            if (!(Character.isLetterOrDigit(bytes[i]) || bytes[i] == '-' || bytes[i] == '_')) {
                return false;
            }
        }
        return false;
    }

    /** 判断元素名之后是否为标签分隔符。 */
    private static boolean isTagSeparator(byte[] bytes, int index) {
        return index < bytes.length && (isTextWhitespace(bytes[index]) || bytes[index] == '>' || bytes[index] == '/');
    }

    /** 创建只用于校验的临时文件。 */
    private static Path createTempFile() throws IOException {
        return Files.createTempFile("axdxa-upload-validation-", ".tmp");
    }

    /** 生成可读的校验异常。 */
    private static FileValidationException reject(String code, Object... args) {
        return new FileValidationException(code, args);
    }
}
