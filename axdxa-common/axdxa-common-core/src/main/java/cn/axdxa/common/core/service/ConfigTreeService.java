package cn.axdxa.common.core.service;

import java.util.List;

/**
 * 通用 多级配置服务
 *
 * @author axdxa
 */
public interface ConfigTreeService {

    /**
     * 通过配置键查询配置名称（「顶级 → 本级」全路径名）
     *
     * <p>业务表存配置键（{@code sys_config_tree.config_key}）而非节点 ID，
     * {@code @Translation(type = TransConstant.CONFIG_TREE_KEY_TO_NAME)} 走这里把键翻译成全路径名。</p>
     *
     * @param keys 配置键串逗号分隔
     * @return 配置名称串逗号分隔（查不到的键跳过）
     */
    String selectConfigTreeNameByKeys(String keys);

    /**
     * 通过配置ID查询该节点连同它全部下级的ID
     *
     * <p>业务按配置树节点筛选时用：选中父节点要能筛出挂在它下级上的数据（树形字段的常规口径），
     * 业务侧单表查询做不到这件事，故由本接口代查。</p>
     *
     * @param id 配置ID
     * @return 节点及其下级的ID列表（含自身）；节点不存在（已删 / 不是配置树的ID）时返回空列表
     */
    List<Long> selectConfigTreeIdsWithDescendants(Long id);

}
