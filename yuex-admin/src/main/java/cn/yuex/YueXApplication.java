package cn.yuex;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.metrics.buffering.BufferingApplicationStartup;

/**
 * 启动程序
 *
 * @author Lion Li
 */

@SpringBootApplication
public class YueXApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(YueXApplication.class);
        application.setApplicationStartup(new BufferingApplicationStartup(2048));
        application.run(args);
        System.out.println("(♥◠‿◠)ﾉﾞ  YueX-Vue-Plus启动成功   ლ(´ڡ`ლ)ﾞ");
    }

}
