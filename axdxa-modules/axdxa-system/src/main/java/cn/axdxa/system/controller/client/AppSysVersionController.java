package cn.axdxa.system.controller.client;

import cn.axdxa.common.core.domain.R;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.json.utils.JsonUtils;
import cn.axdxa.system.service.ISysConfigService;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 移动端版本检查（匿名接口，登录前即可调用）
 *
 * @author axdxa
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/client/system/appVersion")
public class AppSysVersionController {

    /** 移动端版本策略在 sys_config 中的参数键 */
    private static final String APP_VERSION_CONFIG_KEY = "app.version";

    private final ISysConfigService configService;

    /**
     * 判断当前客户端是否需要强制更新
     *
     * @param platform    客户端平台：android / ios / h5
     * @param versionCode 客户端当前的 versionCode
     * @return 是否需要强制更新；配置缺失或解析失败时恒返回不强制
     */
    @GetMapping
    public R<AppVersionVo> check(@RequestParam String platform, @RequestParam Integer versionCode) {
        AppVersionVo result = new AppVersionVo();
        // 参数缺失 / 解析失败 / 无该平台配置一律放行，避免一次配置故障锁死 App
        String configValue = configService.selectConfigByKey(APP_VERSION_CONFIG_KEY);
        if (StringUtils.isBlank(configValue)) {
            log.warn("移动端版本策略未配置，跳过强制更新：configKey={}", APP_VERSION_CONFIG_KEY);
            return R.ok(result);
        }
        Map<String, PlatformPolicy> policyMap;
        try {
            policyMap = JsonUtils.parseObject(configValue, new TypeReference<Map<String, PlatformPolicy>>() {
            });
        } catch (RuntimeException e) {
            log.warn("移动端版本策略解析失败，跳过强制更新：configValue={}", configValue);
            return R.ok(result);
        }
        PlatformPolicy policy = policyMap == null ? null : policyMap.get(platform);
        if (policy == null) {
            log.warn("移动端版本策略缺少平台配置，跳过强制更新：platform={}", platform);
            return R.ok(result);
        }
        // minCode 为空或 <= 0 表示该平台不强制更新
        if (policy.getMinCode() == null || policy.getMinCode() <= 0 || versionCode >= policy.getMinCode()) {
            return R.ok(result);
        }
        result.setForceUpdate(true);
        result.setVersionName(policy.getVersionName());
        result.setUrl(policy.getUrl());
        return R.ok(result);
    }

    /**
     * 版本检查结果
     */
    @Data
    public static class AppVersionVo {

        /** 是否需要强制更新 */
        private boolean forceUpdate;

        /** 目标版本号，用于提示文案 */
        private String versionName;

        /** 安装包 / 应用市场地址 */
        private String url;
    }

    /**
     * 单个平台的版本策略（app.version 参数值里的一项）
     */
    @Data
    public static class PlatformPolicy {

        /** 最低可用 versionCode，低于它强制更新 */
        private Integer minCode;

        /** 目标版本号 */
        private String versionName;

        /** 安装包 / 应用市场地址 */
        private String url;
    }
}
