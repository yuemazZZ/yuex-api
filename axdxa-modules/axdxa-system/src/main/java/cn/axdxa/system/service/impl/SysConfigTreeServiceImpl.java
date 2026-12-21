package cn.axdxa.system.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.lang.tree.Tree;
import cn.hutool.core.lang.tree.parser.NodeParser;
import cn.hutool.core.util.ObjectUtil;
import cn.axdxa.common.core.constant.CacheNames;
import cn.axdxa.common.core.constant.SystemConstants;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.service.ConfigTreeService;
import cn.axdxa.common.core.utils.MapstructUtils;
import cn.axdxa.common.core.utils.SpringUtils;
import cn.axdxa.common.core.utils.StreamUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.core.utils.TreeBuildUtils;
import cn.axdxa.common.mybatis.core.page.PageQuery;
import cn.axdxa.common.mybatis.core.page.TableDataInfo;
import cn.axdxa.common.mybatis.helper.DataBaseHelper;
import cn.axdxa.common.redis.utils.CacheUtils;
import cn.axdxa.system.domain.SysConfigTree;
import cn.axdxa.system.domain.bo.SysConfigTreeBo;
import cn.axdxa.system.domain.vo.SysConfigTreeVo;
import cn.axdxa.system.mapper.SysConfigTreeMapper;
import cn.axdxa.system.service.ISysConfigTreeService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 多级配置Service业务层处理
 *
 * <p>树的完整性（父节点归属、祖级列表、同级重名）全部在这一层把关，接口层不做业务校验。</p>
 *
 * <p>缓存：{@code queryById} / {@code queryByConfigKey} 带 {@code CacheNames.SYS_CONFIG_TREE} 缓存
 * （{@code @Translation} 的 key→名称翻译按行调用 {@code queryByConfigKey}），
 * 三个写方法一律清空整组而不是按 key 精确删 —— 树是一个整体（改父节点会连带动子孙），
 * 且本表节点量级很小，全清比逐个推算「这次改动影响到哪几个 key」更不容易漏。</p>
 *
 * @author axdxa
 * @date 2026-09-20
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysConfigTreeServiceImpl implements ISysConfigTreeService, ConfigTreeService {

    private final SysConfigTreeMapper baseMapper;

    /**
     * 顶层节点的 parent_id
     */
    private static final Long TOP_PARENT_ID = 0L;

    /**
     * 节点全路径名的分隔符（顶级 → 本级，如 {@code 企业/日常排查}）
     */
    private static final String PATH_SEPARATOR = "/";

    /**
     * 树节点解析器：把节点映射为前端下拉树需要的 id/label/parentId/weight
     */
    private static final NodeParser<SysConfigTreeVo, Long> TREE_PARSER = (node, tree) -> {
        tree.setId(node.getId())
            .setParentId(node.getParentId())
            .setName(node.getName())
            .setWeight(node.getOrderNum());
        // 配置值随节点下发（如奖励原因节点上的 10-200）；为空时不带该键
        if (StringUtils.isNotBlank(node.getConfigValue())) {
            tree.putExtra("configValue", node.getConfigValue());
        }
        // 配置键随节点下发（业务选中后按 key 保存、翻译走 CONFIG_TREE_KEY_TO_NAME）；为空时不带该键
        if (StringUtils.isNotBlank(node.getConfigKey())) {
            tree.putExtra("configKey", node.getConfigKey());
        }
    };

    /**
     * 查询多级配置
     *
     * <p>带缓存：树接口按节点回显、以及按 ID 拼全路径名时都会走它。</p>
     *
     * @param id 主键
     * @return 多级配置
     */
    @Cacheable(cacheNames = CacheNames.SYS_CONFIG_TREE, key = "#id")
    @Override
    public SysConfigTreeVo queryById(Long id) {
        return baseMapper.selectVoById(id);
    }

    /**
     * 按配置键查询多级配置
     *
     * <p>带缓存：{@code @Translation} 的 key→名称翻译按行逐条调用它，不缓存就是每次序列化都查一次库；
     * 缓存 key 加 {@code key:} 前缀，避免与按 ID 缓存的条目（缓存 key 是纯数字）混用。</p>
     *
     * @param configKey 配置键
     * @return 多级配置；不存在返回 null
     */
    @Cacheable(cacheNames = CacheNames.SYS_CONFIG_TREE, key = "'key:' + #configKey")
    @Override
    public SysConfigTreeVo queryByConfigKey(String configKey) {
        if (StringUtils.isBlank(configKey)) {
            return null;
        }
        return baseMapper.selectVoOne(Wrappers.lambdaQuery(SysConfigTree.class)
            .eq(SysConfigTree::getConfigKey, configKey));
    }

    /**
     * 分页查询多级配置列表
     *
     * @param bo        查询条件
     * @param pageQuery 分页参数
     * @return 多级配置分页列表
     */
    @Override
    public TableDataInfo<SysConfigTreeVo> queryPageList(SysConfigTreeBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<SysConfigTree> lqw = buildQueryWrapper(bo);
        Page<SysConfigTreeVo> result = baseMapper.selectVoPage(pageQuery.build(), lqw);
        return TableDataInfo.build(result);
    }

    /**
     * 查询符合条件的多级配置列表（扁平，前端拿到后用 handleTree 组装成树）
     *
     * @param bo 查询条件
     * @return 多级配置列表
     */
    @Override
    public List<SysConfigTreeVo> queryList(SysConfigTreeBo bo) {
        LambdaQueryWrapper<SysConfigTree> lqw = buildQueryWrapper(bo);
        return baseMapper.selectVoList(lqw);
    }

    /**
     * 查询多级配置树形结构
     *
     * @param bo 查询条件
     * @return 树形结构列表
     */
    @Override
    public List<Tree<Long>> queryTree(SysConfigTreeBo bo) {
        SysConfigTreeVo root = null;
        if (ObjectUtil.isNotNull(bo.getId())) {
            // 指定了节点：一个节点只属于一个配置域，按它反查配置域后再取整域，避免调用方两处都传
            root = queryById(bo.getId());
            if (ObjectUtil.isNull(root)) {
                return CollUtil.newArrayList();
            }
            bo.setConfigType(root.getConfigType());
        }
        // 列表已在 SQL 里按 parentId/orderNum/id 排好序，建树时兄弟节点的先后即顺序
        List<SysConfigTreeVo> list = queryList(bo);
        // 节点名称换成「顶级 → 本级」的全路径（企业/日常排查）：下拉选中后显示的就是它，
        // 与列表里的 @Translation 同一个口径；节点用整棵树的 Map 取，不额外查库
        Map<Long, SysConfigTreeVo> nodeMap = StreamUtils.toMap(list, SysConfigTreeVo::getId, Function.identity());
        if (ObjectUtil.isNull(root)) {
            // 不指定节点 = 整域（或全部域）的森林；用 buildMultiRoot 是因为 list 可能被条件筛过，
            // 根节点不一定还挂在 parentId=0 上（同 SysDeptServiceImpl#buildDeptTreeSelect）
            List<Tree<Long>> trees = TreeBuildUtils.buildMultiRoot(list, SysConfigTreeVo::getId, SysConfigTreeVo::getParentId, TREE_PARSER);
            fillFullPathName(trees, nodeMap);
            return trees;
        }
        // 指定了节点 = 以它为根的子树：自己作为根节点，它的下级作为子节点
        Tree<Long> node = new Tree<>(TreeBuildUtils.DEFAULT_CONFIG);
        TREE_PARSER.parse(root, node);
        List<Tree<Long>> children = TreeBuildUtils.build(list, root.getId(), TREE_PARSER);
        if (CollUtil.isNotEmpty(children)) {
            node.setChildren(children);
        }
        List<Tree<Long>> trees = CollUtil.newArrayList(node);
        fillFullPathName(trees, nodeMap);
        return trees;
    }

    private LambdaQueryWrapper<SysConfigTree> buildQueryWrapper(SysConfigTreeBo bo) {
        LambdaQueryWrapper<SysConfigTree> lqw = Wrappers.lambdaQuery();
        lqw.eq(bo.getParentId() != null, SysConfigTree::getParentId, bo.getParentId());
        lqw.like(StringUtils.isNotBlank(bo.getName()), SysConfigTree::getName, bo.getName());
        lqw.like(StringUtils.isNotBlank(bo.getConfigKey()), SysConfigTree::getConfigKey, bo.getConfigKey());
        lqw.eq(StringUtils.isNotBlank(bo.getConfigType()), SysConfigTree::getConfigType, bo.getConfigType());
        lqw.eq(StringUtils.isNotBlank(bo.getConfigValue()), SysConfigTree::getConfigValue, bo.getConfigValue());
        // 先按父节点分组再按同级顺序，保证前端 handleTree 组装出的兄弟节点有序（删了 del_flag=0 的记录，靠 @TableLogic 自动过滤）
        lqw.orderByAsc(SysConfigTree::getParentId);
        lqw.orderByAsc(SysConfigTree::getOrderNum);
        lqw.orderByAsc(SysConfigTree::getId);
        return lqw;
    }

    /**
     * 新增多级配置
     *
     * @param bo 多级配置
     * @return 是否新增成功
     */
    @Override
    @CacheEvict(cacheNames = CacheNames.SYS_CONFIG_TREE, allEntries = true)
    public Boolean insertByBo(SysConfigTreeBo bo) {
        SysConfigTree add = MapstructUtils.convert(bo, SysConfigTree.class);
        fillAncestors(add);
        checkNameUnique(add);
        checkConfigKeyUnique(add);
        boolean flag = baseMapper.insert(add) > 0;
        if (flag) {
            bo.setId(add.getId());
        }
        return flag;
    }

    /**
     * 修改多级配置
     *
     * <p>父节点变更时同步重算本节点及全部子孙的 ancestors；配置类型不允许在有子节点时变更
     * （否则子树会跟着跨到另一个配置域）。</p>
     *
     * @param bo 多级配置
     * @return 是否修改成功
     */
    @Override
    @CacheEvict(cacheNames = CacheNames.SYS_CONFIG_TREE, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    public Boolean updateByBo(SysConfigTreeBo bo) {
        SysConfigTree update = MapstructUtils.convert(bo, SysConfigTree.class);
        SysConfigTree old = baseMapper.selectById(update.getId());
        if (ObjectUtil.isNull(old)) {
            throw new ServiceException("配置不存在，无法修改");
        }
        // 未传的字段按原值走，避免下面的「是否变更」判断把 null 当成一次移动/改类型
        if (ObjectUtil.isNull(update.getParentId())) {
            update.setParentId(old.getParentId());
        }
        if (StringUtils.isBlank(update.getConfigType())) {
            update.setConfigType(old.getConfigType());
        }
        if (StringUtils.isBlank(update.getName())) {
            update.setName(old.getName());
        }
        boolean hasChild = hasChildById(update.getId());
        if (hasChild && !StringUtils.equals(old.getConfigType(), update.getConfigType())) {
            throw new ServiceException("存在子节点，不允许修改配置类型");
        }
        if (ObjectUtil.equal(old.getParentId(), update.getParentId())) {
            update.setAncestors(old.getAncestors());
        } else {
            checkNotDescendant(update.getId(), update.getParentId());
            fillAncestors(update);
            updateChildren(update.getId(), update.getAncestors(), old.getAncestors());
        }
        checkNameUnique(update);
        checkConfigKeyUnique(update);
        return baseMapper.updateById(update) > 0;
    }

    /**
     * 校验并批量删除多级配置信息
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    @CacheEvict(cacheNames = CacheNames.SYS_CONFIG_TREE, allEntries = true)
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            for (Long id : ids) {
                if (hasChildById(id)) {
                    throw new ServiceException("存在子节点，不允许删除");
                }
            }
        }
        return baseMapper.deleteByIds(ids) > 0;
    }

    /**
     * 清空多级配置缓存
     */
    @Override
    public void resetConfigTreeCache() {
        CacheUtils.clear(CacheNames.SYS_CONFIG_TREE);
    }

    /**
     * 通过配置键查询配置名称（{@code @Translation} 的 CONFIG_TREE_KEY_TO_NAME 走这里）
     *
     * <p>返回的是「顶级 → 本级」的全路径名（如 {@code 企业/日常排查}），与树接口上的 label 一致
     * —— 同一份展示口径：不同分支下的同名节点（中心/日常排查 与 车间/日常排查）在列表里要能区分开。</p>
     *
     * @param keys 配置键串逗号分隔（对应 sys_config_tree.config_key）
     * @return 配置名称串逗号分隔（查不到的键跳过）
     */
    @Override
    public String selectConfigTreeNameByKeys(String keys) {
        // 走代理调用，否则类内自调用绕开 @Cacheable，缓存形同虚设（同 SysDeptServiceImpl#selectDeptNameByIds）
        ISysConfigTreeService self = SpringUtils.getAopProxy(this);
        List<String> list = new ArrayList<>();
        for (String key : StringUtils.splitList(keys, StringUtils.SEPARATOR)) {
            if (StringUtils.isBlank(key)) {
                continue;
            }
            String name = fullPathName(self.queryByConfigKey(key.trim()), self::queryById);
            if (StringUtils.isNotBlank(name)) {
                list.add(name);
            }
        }
        return StringUtils.joinComma(list);
    }

    /**
     * 通过配置ID查询该节点连同它全部下级的ID（业务按配置树节点筛选走这里）
     *
     * <p>判据是 {@code ancestors}（祖级逗号链，顶层为 '0'，下级为 '0,&lt;父ID&gt;'）：链里含该节点
     * 就是它的下级。只看祖孙、不额外限定 {@code config_type} —— ancestors 是在 {@link #fillAncestors}
     * 里按父节点逐级串起来的，同一个祖先链天然属于同一个配置域。</p>
     *
     * @param id 配置ID
     * @return 节点及其下级的ID列表（含自身）；节点不存在时返回空列表
     */
    @Override
    public List<Long> selectConfigTreeIdsWithDescendants(Long id) {
        // 走代理调用，否则类内自调用绕开 @Cacheable（同 selectConfigTreeNameByKeys）
        ISysConfigTreeService self = SpringUtils.getAopProxy(this);
        if (ObjectUtil.isNull(self.queryById(id))) {
            return CollUtil.newArrayList();
        }
        List<Long> ids = new ArrayList<>();
        ids.add(id);
        // 下级：@TableLogic 会自动补上 del_flag = '0'，find_in_set 由 DataBaseHelper 拼（跨库安全）
        List<SysConfigTree> children = baseMapper.selectList(Wrappers.lambdaQuery(SysConfigTree.class)
            .select(SysConfigTree::getId)
            .apply(DataBaseHelper.findInSet(id, "ancestors")));
        for (SysConfigTree child : children) {
            ids.add(child.getId());
        }
        return ids;
    }

    /**
     * 取节点的「顶级 → 本级」全路径名
     *
     * <p>沿 parentId 一路爬到顶层（parentId = 0）再拼回来 —— 不走 ancestors 列：VO 里没有这个字段，
     * 而且两个调用方其实都拿得到节点（树接口手上是整棵树的节点、翻译接口按 key / ID 走带缓存的查询）。
     * 中间某级取不到（父节点已被删）就止于那一级，不抛异常。</p>
     *
     * @param id     节点ID
     * @param loader 按 ID 取节点，取不到返回 null
     * @return 全路径名；节点本身取不到时返回 null
     */
    private String fullPathName(Long id, Function<Long, SysConfigTreeVo> loader) {
        return fullPathName(loader.apply(id), loader);
    }

    /**
     * 取节点的「顶级 → 本级」全路径名（节点已持有，沿 parentId 逐级上溯）
     *
     * @param node   当前节点，可为 null
     * @param loader 按 ID 取父节点，取不到返回 null
     * @return 全路径名；节点为 null 时返回 null
     */
    private String fullPathName(SysConfigTreeVo node, Function<Long, SysConfigTreeVo> loader) {
        if (ObjectUtil.isNull(node)) {
            return null;
        }
        if (ObjectUtil.equal(node.getParentId(), TOP_PARENT_ID)) {
            return node.getName();
        }
        String parentPath = fullPathName(node.getParentId(), loader);
        return StringUtils.isBlank(parentPath) ? node.getName() : parentPath + PATH_SEPARATOR + node.getName();
    }

    /**
     * 把树上的节点名称换成全路径名（下拉、级联直接用 label，选中后显示的就是全路径）
     *
     * @param trees   待处理的树
     * @param nodeMap 节点ID → 节点（该配置域的全部节点）
     */
    private void fillFullPathName(List<Tree<Long>> trees, Map<Long, SysConfigTreeVo> nodeMap) {
        if (CollUtil.isEmpty(trees)) {
            return;
        }
        for (Tree<Long> tree : trees) {
            String path = fullPathName(tree.getId(), nodeMap::get);
            if (StringUtils.isNotBlank(path)) {
                tree.setName(path);
            }
            fillFullPathName(tree.getChildren(), nodeMap);
        }
    }

    /**
     * 校验父节点并回填父节点ID与祖级列表
     *
     * <p>父节点必须存在、同属一个配置域（同一棵树的 parent_id 只在本域下有意义），
     * 顶层节点（parent_id = 0）的祖级列表取 {@code "0"}，与 sys_dept 的约定一致。</p>
     *
     * @param node 待保存的节点
     */
    private void fillAncestors(SysConfigTree node) {
        Long parentId = ObjectUtil.defaultIfNull(node.getParentId(), TOP_PARENT_ID);
        node.setParentId(parentId);
        if (ObjectUtil.equal(parentId, TOP_PARENT_ID)) {
            node.setAncestors(SystemConstants.ROOT_DEPT_ANCESTORS);
            return;
        }
        SysConfigTree parent = baseMapper.selectById(parentId);
        if (ObjectUtil.isNull(parent)) {
            throw new ServiceException("上级配置不存在");
        }
        if (!StringUtils.equals(parent.getConfigType(), node.getConfigType())) {
            throw new ServiceException("上级配置的配置类型不一致，不能挂到其它配置域的树上");
        }
        node.setAncestors(parent.getAncestors() + StringUtils.SEPARATOR + parentId);
    }

    /**
     * 校验新父节点不是自己或自己的子孙（否则会形成环，树自引用成环后前端渲染会无限递归）
     *
     * @param id       当前节点ID
     * @param parentId 新父节点ID
     */
    private void checkNotDescendant(Long id, Long parentId) {
        if (ObjectUtil.equal(id, parentId)) {
            throw new ServiceException("上级配置不能是自己");
        }
        SysConfigTree parent = baseMapper.selectById(parentId);
        if (ObjectUtil.isNull(parent)) {
            return;
        }
        for (Long pid : StringUtils.splitTo(parent.getAncestors(), Convert::toLong)) {
            if (ObjectUtil.equal(pid, id)) {
                throw new ServiceException("上级配置不能是自己的下级");
            }
        }
    }

    /**
     * 校验同级下配置名称唯一
     *
     * @param node 待保存的节点
     */
    private void checkNameUnique(SysConfigTree node) {
        boolean exist = baseMapper.exists(Wrappers.lambdaQuery(SysConfigTree.class)
            .eq(SysConfigTree::getConfigType, node.getConfigType())
            .eq(SysConfigTree::getParentId, node.getParentId())
            .eq(SysConfigTree::getName, node.getName())
            .ne(ObjectUtil.isNotNull(node.getId()), SysConfigTree::getId, node.getId()));
        if (exist) {
            throw new ServiceException("同级下已存在名称为「{}」的配置", node.getName());
        }
    }

    /**
     * 校验配置键全局唯一（可为空；空值不参与唯一约束）
     *
     * <p>数据库上还有唯一索引兜底，这里提前校验是为了给出可读的错误信息；空白键统一按 null 落库，
     * 避免空串在唯一索引里互相冲突。</p>
     *
     * @param node 待保存的节点
     */
    private void checkConfigKeyUnique(SysConfigTree node) {
        if (StringUtils.isBlank(node.getConfigKey())) {
            node.setConfigKey(null);
            return;
        }
        node.setConfigKey(node.getConfigKey().trim());
        boolean exist = baseMapper.exists(Wrappers.lambdaQuery(SysConfigTree.class)
            .eq(SysConfigTree::getConfigKey, node.getConfigKey())
            .ne(ObjectUtil.isNotNull(node.getId()), SysConfigTree::getId, node.getId()));
        if (exist) {
            throw new ServiceException("配置键「{}」已存在，请换一个", node.getConfigKey());
        }
    }

    /**
     * 是否存在子节点
     *
     * @param id 配置ID
     * @return 结果
     */
    private boolean hasChildById(Long id) {
        return baseMapper.exists(Wrappers.lambdaQuery(SysConfigTree.class)
            .eq(SysConfigTree::getParentId, id));
    }

    /**
     * 父节点变更后，同步重算全部子孙的祖级列表
     *
     * @param id           被移动的节点ID
     * @param newAncestors 新的祖级列表
     * @param oldAncestors 旧的祖级列表
     */
    private void updateChildren(Long id, String newAncestors, String oldAncestors) {
        List<SysConfigTree> children = baseMapper.selectList(new LambdaQueryWrapper<SysConfigTree>()
            .apply(DataBaseHelper.findInSet(id, "ancestors")));
        List<SysConfigTree> list = new ArrayList<>();
        for (SysConfigTree child : children) {
            SysConfigTree node = new SysConfigTree();
            node.setId(child.getId());
            // ancestors 只由数字与逗号组成，这里按前缀替换即可（与 SysDeptServiceImpl#updateDeptChildren 一致）
            node.setAncestors(child.getAncestors().replaceFirst(oldAncestors, newAncestors));
            list.add(node);
        }
        if (CollUtil.isNotEmpty(list)) {
            baseMapper.updateBatchById(list);
        }
    }
}
