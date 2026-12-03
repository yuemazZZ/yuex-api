package cn.yuex.demo.mapper;

import cn.yuex.common.mybatis.annotation.DataColumn;
import cn.yuex.common.mybatis.annotation.DataPermission;
import cn.yuex.common.mybatis.core.mapper.BaseMapperPlus;
import cn.yuex.demo.domain.TestTree;
import cn.yuex.demo.domain.vo.TestTreeVo;

/**
 * 测试树表Mapper接口
 *
 * @author Lion Li
 * @date 2021-07-26
 */
@DataPermission({
    @DataColumn(key = "deptName", value = "dept_id"),
    @DataColumn(key = "userName", value = "user_id")
})
public interface TestTreeMapper extends BaseMapperPlus<TestTree, TestTreeVo> {

}
