package com.stillhere;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * "活着么" (Still Here) 应用主入口
 * 
 * 一款"死人开关"APP：
 * 用户必须在设定的倒计时结束前打卡"续命"
 * 若超时未打卡，系统自动通知其紧急联系人
 */
@SpringBootApplication
@EnableScheduling
@EnableTransactionManagement
@MapperScan("com.stillhere.mapper")
public class StillHereApplication {

    public static void main(String[] args) {
        SpringApplication.run(StillHereApplication.class, args);
    }
}
