package cn.axdxa.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.collection.CollUtil;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.system.domain.SysQuickEntry;
import cn.axdxa.system.domain.SysUserQuickEntry;
import cn.axdxa.system.domain.bo.MyQuickEntryBo;
import cn.axdxa.system.domain.bo.SysQuickEntryBo;
import cn.axdxa.system.domain.vo.SysQuickEntryVo;
import cn.axdxa.system.mapper.SysQuickEntryMapper;
import cn.axdxa.system.mapper.SysUserQuickEntryMapper;
import cn.axdxa.system.service.ISysQuickEntryService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 常用功能Service业务层处理
 *
 * @author axdxa
 * @date 2026-09-13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysQuickEntryServiceImpl implements ISysQuickEntryService {

    /**
     * 状态：正常
     */
    private static final String STATUS_NORMAL = "0";

    /**
     * 是否：是
     */
    private static final String YES = "Y";

    /**
     * 是否展示：展示
     */
    private static final String VISIBLE = "1";

    /**
     * 是否展示：隐藏
     */
    private static final String HIDDEN = "0";

    private final SysQuickEntryMapper baseMapper;

    private final SysUserQuickEntryMapper userQuickEntryMapper;

    /**
     * 查询常用功能条目
     *
     * @param entryId 主键
     * @return 常用功能条目
     */
    @Override
    public SysQuickEntryVo queryById(Long entryId) {
        return baseMapper.selectVoById(entryId);
    }

    /**
     * 分页查询常用功能条目列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 常用功能条目分页列表
     */
    @Override
    public TableDataInfo<SysQuickEntryVo> queryPageList(SysQuickEntryBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysQuickEntry> lqw = buildQueryWrapper(bo);
        Page<SysQuickEntryVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(result);
    }

    /**
     * 查询符合条件的常用功能条目列表
     *
     * @param bo 查询条件
     * @return 常用功能条目列表
     */
    @Override
    public List<SysQuickEntryVo> queryList(SysQuickEntryBo bo) {
        return baseMapper.selectVoList(buildQueryWrapper(bo));
    }

    /**
     * 构建查询条件
     *
     * @param bo 查询条件
     * @return 查询包装器
     */
    private LambdaQueryWrapper<SysQuickEntry> buildQueryWrapper(SysQuickEntryBo bo) {
        LambdaQueryWrapper<SysQuickEntry> lqw = Wrappers.lambdaQuery();
        lqw.like(StringUtils.isNotBlank(bo.getEntryName()), SysQuickEntry::getEntryName, bo.getEntryName());
        lqw.eq(StringUtils.isNotBlank(bo.getLinkType()), SysQuickEntry::getLinkType, bo.getLinkType());
        lqw.eq(StringUtils.isNotBlank(bo.getIsDefault()), SysQuickEntry::getIsDefault, bo.getIsDefault());
        lqw.eq(StringUtils.isNotBlank(bo.getStatus()), SysQuickEntry::getStatus, bo.getStatus());
        lqw.orderByAsc(SysQuickEntry::getOrderNum);
        return lqw;
    }

    /**
     * 新增常用功能条目
     *
     * @param bo 常用功能条目
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(SysQuickEntryBo bo) {
        SysQuickEntry add = MapstructUtils.convert(bo, SysQuickEntry.class);
        validEntityBeforeSave(add);
        boolean flag = baseMapper.insert(add) > 0;
        if (flag) {
            bo.setEntryId(add.getEntryId());
        }
        return flag;
    }

    /**
     * 修改常用功能条目
     *
     * @param bo 常用功能条目
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(SysQuickEntryBo bo) {
        SysQuickEntry update = MapstructUtils.convert(bo, SysQuickEntry.class);
        validEntityBeforeSave(update);
        return baseMapper.updateById(update) > 0;
    }

    /**
     * 保存前的数据校验
     *
     * @param entity 待保存的条目
     */
    private void validEntityBeforeSave(SysQuickEntry entity) {
        // 跳转地址唯一：重复配置会让首页出现两个指向同一页面的入口
        LambdaQueryWrapper<SysQuickEntry> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysQuickEntry::getPath, entity.getPath());
        lqw.ne(entity.getEntryId() != null, SysQuickEntry::getEntryId, entity.getEntryId());
        if (baseMapper.exists(lqw)) {
            throw new ServiceException("跳转地址「{}」已存在，请勿重复配置", entity.getPath());
        }
    }

    /**
     * 校验并批量删除常用功能条目信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid && CollUtil.isNotEmpty(ids)) {
            // 一并清掉所有用户对这些条目的个性化覆盖行，避免留下指向已删条目的孤儿数据
            LambdaQueryWrapper<SysUserQuickEntry> lqw = Wrappers.lambdaQuery();
            lqw.in(SysUserQuickEntry::getEntryId, ids);
            userQuickEntryMapper.delete(lqw);
        }
        return baseMapper.deleteByIds(ids) > 0;
    }

    /**
     * 查询当前登录人首页实际展示的常用功能
     *
     * @return 当前登录人的常用功能列表
     */
    @Override
    public List<SysQuickEntryVo> queryMyEntries() {
        Long userId = LoginHelper.getUserId();
        List<SysQuickEntry> catalog = listAccessibleEntries();
        Map<Long, SysUserQuickEntry> overrideMap = mapUserOverride(userId);
        // 逐个判断是否展示：有覆盖行以覆盖行为准，无覆盖行回落到目录的默认标记
        List<SysQuickEntry> visible = catalog.stream()
            .filter(entry -> {
                SysUserQuickEntry override = overrideMap.get(entry.getEntryId());
                return override != null ? VISIBLE.equals(override.getVisible()) : YES.equals(entry.getIsDefault());
            })
            .collect(Collectors.toList());
        // 排序优先用用户自定义的顺序，其次用目录顺序
        visible.sort(Comparator.comparingInt(entry -> resolveOrderNum(entry, overrideMap.get(entry.getEntryId()))));
        return MapstructUtils.convert(visible, SysQuickEntryVo.class);
    }

    /**
     * 查询当前登录人可选的常用功能全集
     *
     * @return 当前登录人可选的常用功能列表
     */
    @Override
    public List<SysQuickEntryVo> queryMyOptional() {
        return MapstructUtils.convert(listAccessibleEntries(), SysQuickEntryVo.class);
    }

    /**
     * 保存当前登录人的常用功能选择
     *
     * <p>整体重写：先清空该用户的旧覆盖行，再按入参重建。写入规则见方法内注释。</p>
     *
     * @param bo 用户选中的条目（列表顺序即展示顺序）
     * @return 是否保存成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean saveMyEntries(MyQuickEntryBo bo) {
        Long userId = LoginHelper.getUserId();
        // 去重但保留用户选择的顺序（列表位置即展示顺序）
        List<Long> selectedIds = CollUtil.isEmpty(bo.getEntryIds())
            ? List.of()
            : bo.getEntryIds().stream().filter(Objects::nonNull).distinct().toList();

        // 1、入参条目必须都存在且已启用，否则会把无效条目写进覆盖表
        if (CollUtil.isNotEmpty(selectedIds)) {
            List<SysQuickEntry> selected = baseMapper.selectByIds(selectedIds);
            if (selected.size() != selectedIds.size()) {
                throw new ServiceException("存在无效的常用功能条目，请刷新后重试");
            }
            if (selected.stream().anyMatch(entry -> !STATUS_NORMAL.equals(entry.getStatus()))) {
                throw new ServiceException("存在已停用的常用功能条目，请刷新后重试");
            }
        }

        // 2、整体重写：先清空旧覆盖行，避免历史选择残留
        LambdaQueryWrapper<SysUserQuickEntry> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysUserQuickEntry::getUserId, userId);
        userQuickEntryMapper.delete(lqw);

        List<SysUserQuickEntry> rows = new ArrayList<>();
        // 3、用户选中的条目：按列表位置写正序 order_num
        for (int i = 0; i < selectedIds.size(); i++) {
            rows.add(buildOverride(userId, selectedIds.get(i), VISIBLE, i + 1));
        }

        // 4、目录中「默认展示」但用户没选的条目，补一条显式隐藏 ——
        //    否则它们会被当成"未表态"，在下次查询时又冒出来
        LambdaQueryWrapper<SysQuickEntry> defaultLqw = Wrappers.lambdaQuery();
        defaultLqw.select(SysQuickEntry::getEntryId);
        defaultLqw.eq(SysQuickEntry::getIsDefault, YES);
        baseMapper.selectList(defaultLqw).stream()
            .map(SysQuickEntry::getEntryId)
            .filter(entryId -> !selectedIds.contains(entryId))
            .forEach(entryId -> rows.add(buildOverride(userId, entryId, HIDDEN, 0)));

        if (CollUtil.isNotEmpty(rows)) {
            userQuickEntryMapper.insertBatch(rows);
        }
        return true;
    }

    /**
     * 恢复当前登录人的常用功能为管理员配置的默认集
     *
     * @return 是否恢复成功
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean resetMyEntries() {
        // 覆盖行全部删除后，查询会自然回落到目录的 isDefault
        LambdaQueryWrapper<SysUserQuickEntry> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysUserQuickEntry::getUserId, LoginHelper.getUserId());
        userQuickEntryMapper.delete(lqw);
        return true;
    }

    /**
     * 查询当前登录人有权访问的已启用条目
     *
     * <p>权限判断走 {@link StpUtil#hasPermission} 而非直接比对权限集合，以复用 Sa-Token 的通配匹配
     * （超级管理员持有 {@code *:*:*}，逐字比对会漏判）。perms 为空的条目（如「我的待办」）不做权限判断，
     * 其可见性只能由前端的路由可达性兜底。</p>
     *
     * @return 有权访问的条目列表
     */
    private List<SysQuickEntry> listAccessibleEntries() {
        LambdaQueryWrapper<SysQuickEntry> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysQuickEntry::getStatus, STATUS_NORMAL);
        lqw.orderByAsc(SysQuickEntry::getOrderNum);
        return baseMapper.selectList(lqw).stream()
            .filter(entry -> StringUtils.isBlank(entry.getPerms()) || StpUtil.hasPermission(entry.getPerms()))
            .collect(Collectors.toList());
    }

    /**
     * 查询指定用户的个性化覆盖行，以条目ID为键
     *
     * @param userId 用户ID
     * @return 条目ID -> 覆盖行
     */
    private Map<Long, SysUserQuickEntry> mapUserOverride(Long userId) {
        LambdaQueryWrapper<SysUserQuickEntry> lqw = Wrappers.lambdaQuery();
        lqw.eq(SysUserQuickEntry::getUserId, userId);
        return userQuickEntryMapper.selectList(lqw).stream()
            .collect(Collectors.toMap(SysUserQuickEntry::getEntryId, Function.identity()));
    }

    /**
     * 解析条目的最终排序值
     *
     * @param entry    目录条目
     * @param override 该条目的用户覆盖行，可能为 null
     * @return 排序值
     */
    private int resolveOrderNum(SysQuickEntry entry, SysUserQuickEntry override) {
        if (override != null && override.getOrderNum() != null) {
            return override.getOrderNum();
        }
        return entry.getOrderNum() == null ? 0 : entry.getOrderNum();
    }

    /**
     * 构建一条用户个性化覆盖行
     *
     * @param userId   用户ID
     * @param entryId  条目ID
     * @param visible  是否展示（0隐藏 1展示）
     * @param orderNum 排序值
     * @return 覆盖行
     */
    private SysUserQuickEntry buildOverride(Long userId, Long entryId, String visible, int orderNum) {
        SysUserQuickEntry row = new SysUserQuickEntry();
        row.setUserId(userId);
        row.setEntryId(entryId);
        row.setVisible(visible);
        row.setOrderNum(orderNum);
        return row;
    }

}
