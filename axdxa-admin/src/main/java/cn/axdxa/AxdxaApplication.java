package cn.axdxa;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 启动程序
 *
 * @author Lion Li
 */

@SpringBootApplication
public class AxdxaApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(AxdxaApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        System.out.println("(♥◠‿◠)ﾉﾞ  Axdxa-Vue-Plus启动成功   ლ(´ڡ`ლ)ﾞ");
    }

}
