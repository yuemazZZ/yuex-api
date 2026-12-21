package cn.axdxa.system.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import cn.axdxa.common.core.constant.CacheNames;
import cn.axdxa.common.core.domain.dto.OssDTO;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.service.OssService;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.SpringUtils;
import cn.axdxa.common.core.utils.StreamUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.core.utils.file.FileUtils;
import cn.axdxa.common.file.validator.FileContentValidator;
import cn.axdxa.common.file.validator.FileValidationResult;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.oss.core.OssClient;
import cn.axdxa.common.oss.entity.UploadResult;
import cn.axdxa.common.oss.enums.AccessPolicyType;
import cn.axdxa.common.oss.factory.OssFactory;
import cn.axdxa.system.domain.SysOss;
import cn.axdxa.system.domain.SysOssExt;
import cn.axdxa.system.domain.bo.SysOssBo;
import cn.axdxa.system.domain.vo.SysOssVo;
import cn.axdxa.system.mapper.SysOssMapper;
import cn.axdxa.system.service.ISysOssService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 文件上传 服务层实现
 *
 * @author Lion Li
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysOssServiceImpl implements ISysOssService, OssService {

    private final SysOssMapper baseMapper;

    /** 上传前内容校验服务，统一覆盖所有经本服务写入的对象。 */
    private final FileContentValidator fileContentValidator;

    /**
     * 查询OSS对象存储列表
     *
     * @param bo        OSS对象存储分页查询对象
     * @param pageQuery 分页查询实体类
     * @return 结果
     */
    @Override
    public TableDataInfo<SysOssVo> queryPageList(SysOssBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysOss> lqw = buildQueryWrapper(bo);
        Page<SysOssVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        List<SysOssVo> filterResult = StreamUtils.toList(result.getRecords(), this::matchingUrl);
        result.setRecords(filterResult);
        return TableDataInfo.build(result);
    }

    /**
     * 根据一组 ossIds 获取对应的 SysOssVo 列表
     *
     * @param ossIds 一组文件在数据库中的唯一标识集合
     * @return 包含 SysOssVo 对象的列表
     */
    @Override
    public List<SysOssVo> listByIds(Collection<Long> ossIds) {
        List<SysOssVo> list = new ArrayList<>();
        SysOssServiceImpl ossService = SpringUtils.getAopProxy(this);
        for (Long id : ossIds) {
            SysOssVo vo = ossService.getById(id);
            if (ObjectUtil.isNotNull(vo)) {
                try {
                    list.add(this.matchingUrl(vo));
                } catch (Exception ignored) {
                    // 如果oss异常无法连接则将数据直接返回
                    list.add(vo);
                }
            }
        }
        return list;
    }

    /**
     * 根据一组 ossIds 获取对应文件的 URL 列表
     *
     * @param ossIds 以逗号分隔的 ossId 字符串
     * @return 以逗号分隔的文件 URL 字符串
     */
    @Override
    public String selectUrlByIds(String ossIds) {
        List<String> list = new ArrayList<>();
        SysOssServiceImpl ossService = SpringUtils.getAopProxy(this);
        for (Long id : StringUtils.splitTo(ossIds, Convert::toLong)) {
            SysOssVo vo = ossService.getById(id);
            if (ObjectUtil.isNotNull(vo)) {
                try {
                    list.add(this.matchingUrl(vo).getUrl());
                } catch (Exception ignored) {
                    // 如果oss异常无法连接则将数据直接返回
                    list.add(vo.getUrl());
                }
            }
        }
        return StringUtils.joinComma(list);
    }

    @Override
    public List<OssDTO> selectByIds(String ossIds) {
        List<OssDTO> list = new ArrayList<>();
        for (Long id : StringUtils.splitTo(ossIds, Convert::toLong)) {
            SysOssVo vo = SpringUtils.getAopProxy(this).getById(id);
            if (ObjectUtil.isNotNull(vo)) {
                try {
                    vo.setUrl(this.matchingUrl(vo).getUrl());
                    list.add(BeanUtil.toBean(vo, OssDTO.class));
                } catch (Exception ignored) {
                    // 如果oss异常无法连接则将数据直接返回
                    list.add(BeanUtil.toBean(vo, OssDTO.class));
                }
            }
        }
        return list;
    }

    private LambdaQueryWrapper<SysOss> buildQueryWrapper(SysOssBo bo) {
        Map<String, Object> params = bo.getParams();
        LambdaQueryWrapper<SysOss> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(bo.getFileName()), SysOss::getFileName, bo.getFileName());
        lqw.like(StringUtils.isNotBlank(bo.getOriginalName()), SysOss::getOriginalName, bo.getOriginalName());
        lqw.eq(StringUtils.isNotBlank(bo.getFileSuffix()), SysOss::getFileSuffix, bo.getFileSuffix());
        lqw.eq(StringUtils.isNotBlank(bo.getUrl()), SysOss::getUrl, bo.getUrl());
        lqw.between(params.get("beginCreateTime") != null && params.get("endCreateTime") != null,
            SysOss::getCreateTime, params.get("beginCreateTime"), params.get("endCreateTime"));
        lqw.eq(ObjectUtil.isNotNull(bo.getCreateBy()), SysOss::getCreateBy, bo.getCreateBy());
        lqw.eq(StringUtils.isNotBlank(bo.getService()), SysOss::getService, bo.getService());
        lqw.orderByAsc(SysOss::getOssId);
        return lqw;
    }

    /**
     * 根据 ossId 从缓存或数据库中获取 SysOssVo 对象
     *
     * @param ossId 文件在数据库中的唯一标识
     * @return SysOssVo 对象，包含文件信息
     */
    @Cacheable(cacheNames = CacheNames.SYS_OSS, key = "#ossId")
    @Override
    public SysOssVo getById(Long ossId) {
        return baseMapper.selectVoById(ossId);
    }


    /**
     * 文件下载方法，支持一次性下载完整文件
     *
     * @param ossId    OSS对象ID
     * @param response HttpServletResponse对象，用于设置响应头和向客户端发送文件内容
     */
    @Override
    public void download(Long ossId, HttpServletResponse response) throws IOException {
        SysOssVo sysOss = SpringUtils.getAopProxy(this).getById(ossId);
        if (ObjectUtil.isNull(sysOss)) {
            throw new ServiceException("文件数据不存在!");
        }
        FileUtils.setAttachmentResponseHeader(response, sysOss.getOriginalName());
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE + "; charset=UTF-8");
        OssClient storage = OssFactory.instance(sysOss.getService());
        storage.download(sysOss.getFileName(), response.getOutputStream(), response::setContentLengthLong);
    }

    /**
     * 读取文件字节
     *
     * @param ossId OSS对象ID
     * @return 文件字节；对象不存在返回 null
     */
    @Override
    public byte[] readBytes(Long ossId) {
        // 走 AOP 代理调用，命中 getById 上的 @Cacheable 缓存
        SysOssVo sysOss = SpringUtils.getAopProxy(this).getById(ossId);
        if (ObjectUtil.isNull(sysOss)) {
            return null;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        OssFactory.instance(sysOss.getService()).download(sysOss.getFileName(), out, null);
        return out.toByteArray();
    }

    /**
     * 上传 MultipartFile 到对象存储服务，并保存文件信息到数据库
     *
     * @param file 要上传的 MultipartFile 对象
     * @return 上传成功后的 SysOssVo 对象，包含文件信息
     * @throws ServiceException 如果上传过程中发生异常，则抛出 ServiceException 异常
     */
    @Override
    public SysOssVo upload(MultipartFile file) {
        if (ObjectUtil.isNull(file) || file.isEmpty()) {
            throw new ServiceException("上传文件不能为空");
        }
        String originalfileName = file.getOriginalFilename();
        FileValidationResult actual;
        byte[] bytes;
        try {
            // 先读取内容并校验，不接触 OSS、不注册对象；文件处理仅在此入口做一次。
            actual = fileContentValidator.validate(file);
            bytes = file.getBytes();
        } catch (IOException e) {
            log.error("读取上传文件失败，文件名：{}", originalfileName, e);
            throw new ServiceException("读取上传文件失败，请重试");
        }
        String suffix = actual.suffix();
        return storeUpload(bytes, originalfileName, suffix, actual);
    }

    /**
     * 上传已经校验的文件内容，使用和上传对象一致的对象键、元数据格式。
     *
     * @param bytes 实际文件字节
     * @param originalfileName 文件原始名称
     * @param suffix 规范化后缀
     * @param actual 已确认的校验结果
     * @return 对象存储结果及可信元数据
     */
    private SysOssVo storeUpload(byte[] bytes, String originalfileName, String suffix, FileValidationResult actual) {
        OssClient storage = OssFactory.instance();
        UploadResult uploadResult = storage.uploadSuffix(new ByteArrayInputStream(bytes), suffix, actual.size(), actual.contentType());
        SysOssExt ext1 = new SysOssExt();
        ext1.setFileSize(actual.size());
        ext1.setContentType(actual.contentType());
        return buildResultEntity(originalfileName, suffix, storage.getConfigKey(), uploadResult, ext1);
    }

    @Override
    public SysOssVo upload(byte[] bytes, String fileName, String... allowedExtensions) {
        if (ObjectUtil.isEmpty(bytes)) {
            throw new ServiceException("上传文件不能为空");
        }
        FileValidationResult actual;
        try {
            actual = fileContentValidator.validate(bytes, fileName, allowedExtensions);
        } catch (IOException e) {
            log.error("读取上传文件失败，文件名：{}", fileName, e);
            throw new ServiceException("读取上传文件失败，请重试");
        }
        return storeUpload(bytes, fileName, actual.suffix(), actual);
    }

    /**
     * 上传文件到对象存储服务，并保存文件信息到数据库
     *
     * @param file 要上传的文件对象
     * @return 上传成功后的 SysOssVo 对象，包含文件信息
     */
    @Override
    public SysOssVo upload(File file) {
        if (ObjectUtil.isNull(file) || !file.isFile() || file.length() <= 0) {
            throw new ServiceException("上传文件不能为空");
        }
        String originalfileName = file.getName();
        FileValidationResult actual;
        try {
            actual = fileContentValidator.validate(file, originalfileName);
        } catch (IOException e) {
            log.error("读取上传文件失败，文件名：{}", originalfileName, e);
            throw new ServiceException("读取上传文件失败，请重试");
        }
        String suffix = actual.suffix();
        OssClient storage = OssFactory.instance();
        long length = file.length();
        // 真正存储时只读取一次本地文件内容，不在内存重复保存大文件。
        UploadResult uploadResult;
        try (InputStream input = java.nio.file.Files.newInputStream(file.toPath())) {
            uploadResult = storage.uploadSuffix(input, suffix, actual.size(), actual.contentType());
        } catch (IOException e) {
            log.error("读取上传文件失败，文件名：{}", originalfileName, e);
            throw new ServiceException("读取上传文件失败，请重试");
        }
        SysOssExt ext1 = new SysOssExt();
        ext1.setFileSize(length);
        ext1.setContentType(actual.contentType());
        // 文件存储成功后统一记录可信类型，与 MultipartFile 入口保持一致。
        return buildResultEntity(originalfileName, suffix, storage.getConfigKey(), uploadResult, ext1);
    }

    @NotNull
    private SysOssVo buildResultEntity(String originalfileName, String suffix, String configKey, UploadResult uploadResult, SysOssExt ext1) {
        SysOss oss = new SysOss();
        oss.setUrl(uploadResult.getUrl());
        oss.setFileSuffix(suffix);
        oss.setFileName(uploadResult.getFilename());
        oss.setOriginalName(originalfileName);
        oss.setService(configKey);
        oss.setExt1(JsonUtils.toJsonString(ext1));
        baseMapper.insert(oss);
        SysOssVo sysOssVo = MapstructUtils.convert(oss, SysOssVo.class);
        return this.matchingUrl(sysOssVo);
    }

    /**
     * 删除OSS对象存储
     *
     * @param ids     OSS对象ID串
     * @param isValid 判断是否需要校验
     * @return 结果
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            // 做一些业务上的校验,判断是否需要校验
        }
        List<SysOss> list = baseMapper.selectByIds(ids);
        for (SysOss sysOss : list) {
            OssClient storage = OssFactory.instance(sysOss.getService());
            storage.delete(sysOss.getUrl());
        }
        return baseMapper.deleteByIds(ids) > 0;
    }

    /**
     * 桶类型为 private 的URL 修改为临时URL时长为120s
     *
     * @param oss OSS对象
     * @return oss 匹配Url的OSS对象
     */
    private SysOssVo matchingUrl(SysOssVo oss) {
        OssClient storage = OssFactory.instance(oss.getService());
        // 仅修改桶类型为 private 的URL，临时URL时长为120s
        if (AccessPolicyType.PRIVATE == storage.getAccessPolicy()) {
            oss.setUrl(storage.createPresignedGetUrl(oss.getFileName(), Duration.ofSeconds(120)));
        }
        return oss;
    }
}
