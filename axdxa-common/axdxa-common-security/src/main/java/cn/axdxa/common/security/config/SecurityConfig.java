package cn.axdxa.common.security.config;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.filter.SaServletFilter;
import cn.dev33.satoken.httpauth.basic.SaHttpBasicUtil;
import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.util.SaResult;
import cn.dev33.satoken.util.SaTokenConsts;
import cn.axdxa.common.core.constant.HttpStatus;
import cn.axdxa.common.core.enums.UserType;
import cn.axdxa.common.core.exception.ServiceException;
import cn.axdxa.common.core.utils.ServletUtils;
import cn.axdxa.common.core.utils.SpringUtils;
import cn.axdxa.common.core.utils.StringUtils;
import cn.axdxa.common.satoken.utils.LoginHelper;
import cn.axdxa.common.security.config.properties.SecurityProperties;
import cn.axdxa.common.security.handler.AllUrlHandler;
import cn.axdxa.common.security.helper.ForceChangePwdHelper;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 权限安全配置
 *
 * @author Lion Li
 */

@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(SecurityProperties.class)
@RequiredArgsConstructor
public class SecurityConfig implements WebMvcConfigurer {

    private final SecurityProperties securityProperties;
    @Value("${sse.path}")
    private String ssePath;

    /**
     * 注册sa-token的拦截器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 注册路由拦截器，自定义验证规则
        HandlerInterceptor authInterceptor = skipAsyncDispatch(new SaInterceptor(handler -> {
                AllUrlHandler allUrlHandler = SpringUtils.getBean(AllUrlHandler.class);
                // 登录验证 -- 排除多个路径
                SaRouter
                    // 获取所有的
                    .match(allUrlHandler.getUrls())
                    // 对未排除的路径进行检查
                    .check(() -> {
                        HttpServletRequest request = ServletUtils.getRequest();
                        HttpServletResponse response = ServletUtils.getResponse();
                        response.setContentType(SaTokenConsts.CONTENT_TYPE_APPLICATION_JSON);
                        // 检查是否登录 是否有token
                        StpUtil.checkLogin();

                        // app_user 不允许访问管理端接口（/client/** 已被排除，此处拦截的均为管理端接口）
                        if (UserType.APP_USER.equals(LoginHelper.getUserType())) {
                            throw new ServiceException("app_user 用户不允许访问管理端接口");
                        }

                        // 检查 header 与 param 里的 clientid 与 token 里的是否一致
                        String headerCid = request.getHeader(LoginHelper.CLIENT_KEY);
                        String paramCid = ServletUtils.getParameter(LoginHelper.CLIENT_KEY);
                        String clientId = StpUtil.getExtra(LoginHelper.CLIENT_KEY).toString();
                        if (!StringUtils.equalsAny(clientId, headerCid, paramCid)) {
                            // token 无效
                            throw NotLoginException.newInstance(StpUtil.getLoginType(),
                                "-100", "客户端ID与Token不匹配",
                                StpUtil.getTokenValue());
                        }

                        // 初始密码未修改前只放行改密相关接口，防止绕过前端直接调用业务接口
                        ForceChangePwdHelper.check();

                        // 有效率影响 用于临时测试
                        // if (log.isDebugEnabled()) {
                        //     log.info("剩余有效时间: {}", StpUtil.getTokenTimeout());
                        //     log.info("临时有效时间: {}", StpUtil.getTokenActivityTimeout());
                        // }

                    });
            }));
        registry.addInterceptor(authInterceptor).addPathPatterns("/**")
            // 排除不需要拦截的路径
            .excludePathPatterns(securityProperties.getExcludes())
            .excludePathPatterns(ssePath);

        // 用户端接口注解鉴权：/client/** 已被主拦截器排除，单独注册注解模式拦截器，
        // 支持 @SaCheckLogin / @SaCheckPermission / @SaCheckRole 等注解，不影响管理端原有鉴权；
        // 同时做「初始密码未修改」拦截，与管理端同一套白名单
        HandlerInterceptor clientInterceptor = skipAsyncDispatch(
            new SaInterceptor(handler -> ForceChangePwdHelper.check()));
        registry.addInterceptor(clientInterceptor).addPathPatterns("/client/**");
    }

    /**
     * 包装拦截器：跳过 Servlet 异步派发（DispatcherType.ASYNC）
     *
     * <p>SSE / DeferredResult 这类异步请求在响应完成时，Servlet 容器会再派发一次请求
     * （{@code AsyncContext.dispatch()}），Spring MVC 会重新执行一遍拦截器。此时请求已经
     * 完成鉴权与业务处理，异步线程上也没有 Sa-Token 的 ThreadLocal 上下文，
     * 再执行 {@link SaInterceptor} 会抛 {@code SaTokenContextException: SaTokenContext 上下文尚未初始化}，
     * 表现为前端收到「发生未知异常」。</p>
     *
     * <p>异步派发阶段只需要把已写好的响应收尾，不需要重新鉴权，因此这里直接放行。</p>
     *
     * @param delegate 原拦截器
     * @return 跳过异步派发的包装拦截器
     */
    private HandlerInterceptor skipAsyncDispatch(HandlerInterceptor delegate) {
        return new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
                if (DispatcherType.ASYNC.equals(request.getDispatcherType())) {
                    return true;
                }
                return delegate.preHandle(request, response, handler);
            }

            @Override
            public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                                   @Nullable ModelAndView modelAndView) throws Exception {
                if (!DispatcherType.ASYNC.equals(request.getDispatcherType())) {
                    delegate.postHandle(request, response, handler, modelAndView);
                }
            }

            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                        @Nullable Exception ex) throws Exception {
                if (!DispatcherType.ASYNC.equals(request.getDispatcherType())) {
                    delegate.afterCompletion(request, response, handler, ex);
                }
            }
        };
    }

    /**
     * 对 actuator 健康检查接口 做账号密码鉴权
     */
    @Bean
    public SaServletFilter getSaServletFilter() {
        String username = SpringUtils.getProperty("spring.boot.admin.client.username");
        String password = SpringUtils.getProperty("spring.boot.admin.client.password");
        return new SaServletFilter()
            .addInclude("/actuator", "/actuator/**")
            .setAuth(obj -> {
                SaHttpBasicUtil.check(username + ":" + password);
            })
            .setError(e -> {
                HttpServletResponse response = ServletUtils.getResponse();
                response.setContentType(SaTokenConsts.CONTENT_TYPE_APPLICATION_JSON);
                return SaResult.error(e.getMessage()).setCode(HttpStatus.UNAUTHORIZED);
            });
    }

}
