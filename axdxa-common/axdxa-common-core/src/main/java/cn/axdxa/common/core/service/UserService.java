package cn.axdxa.common.core.service;

import cn.axdxa.common.core.domain.dto.UserDTO;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 通用 用户服务
 *
 * @author Lion Li
 */
public interface UserService {

    /**
     * 通过用户ID查询用户账户
     *
     * @param userId 用户ID
     * @return 用户账户
     */
    String selectUserNameById(Long userId);

    /**
     * 通过用户ID查询用户昵称
     *
     * @param userId 用户ID
     * @return 用户昵称
     */
    String selectNicknameById(Long userId);

    /**
     * 通过用户ID查询用户昵称
     *
     * @param userIds 用户ID 多个用逗号隔开
     * @return 用户昵称
     */
    String selectNicknameByIds(String userIds);

    /**
     * 通过用户ID查询用户手机号
     *
     * @param userId 用户id
     * @return 用户手机号
     */
    String selectPhonenumberById(Long userId);

    /**
     * 通过用户ID查询用户邮箱
     *
     * @param userId 用户id
     * @return 用户邮箱
     */
    String selectEmailById(Long userId);

    /**
     * 通过用户ID查询用户列表
     *
     * @param userIds 用户ids
     * @return 用户列表
     */
    List<UserDTO> selectListByIds(List<Long> userIds);

    /**
     * 通过角色ID查询用户ID
     *
     * @param roleIds 角色ids
     * @return 用户ids
     */
    List<Long> selectUserIdsByRoleIds(List<Long> roleIds);

    /**
     * 通过角色ID查询用户
     *
     * @param roleIds 角色ids
     * @return 用户
     */
    List<UserDTO> selectUsersByRoleIds(List<Long> roleIds);

    /**
     * 通过部门ID查询用户
     *
     * @param deptIds 部门ids
     * @return 用户
     */
    List<UserDTO> selectUsersByDeptIds(List<Long> deptIds);

    /**
     * 通过用户昵称批量查询用户
     *
     * <p>给「按 Excel 里填的昵称回查用户 ID」这类场景用：昵称<b>不是唯一键</b>，重名时同一昵称会返回多条，
     * 调用方需自行判重（无法确定是哪一个时报错，而不是随便取一个）。不按账号状态过滤 —— 查的是历史数据里
     * 的经办人，停用用户同样要能对上。</p>
     *
     * @param nickNames 用户昵称集合
     * @return 用户列表（入参为空时返回空列表）
     */
    List<UserDTO> selectUsersByNickNames(Collection<String> nickNames);

    /**
     * 按昵称模糊查询用户ID（列表筛选场景，跨模块使用，避免业务模块直接写 sys_user 子查询）
     *
     * @param nickName 昵称关键字
     * @return 命中的用户ID列表（入参为空时返回空列表）
     */
    List<Long> selectUserIdsByNickNameLike(String nickName);

    /**
     * 通过岗位ID查询用户
     *
     * @param postIds 岗位ids
     * @return 用户
     */
    List<UserDTO> selectUsersByPostIds(List<Long> postIds);

    /**
     * 根据用户 ID 列表查询用户昵称映射关系
     *
     * @param userIds 用户 ID 列表
     * @return Map，其中 key 为用户 ID，value 为对应的用户昵称
     */
    Map<Long, String> selectUserNicksByIds(List<Long> userIds);

    /**
     * 根据用户 ID 列表查询用户手机号映射关系
     *
     * @param userIds 用户 ID 列表
     * @return Map，其中 key 为用户 ID，value 为对应的手机号
     */
    Map<Long, String> selectPhonenumbersByIds(List<Long> userIds);

}
