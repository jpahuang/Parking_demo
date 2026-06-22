package com.parking;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * AI Signal Control Platform - Spring Boot Application Entry.
 */
@SpringBootApplication
@MapperScan("com.parking.mapper")
@EnableScheduling
@EnableAsync
public class TrafficApplication {

    public static void main(String[] args) {
        SpringApplication.run(TrafficApplication.class, args);
        System.out.println("""
                 ___   ______  _____          _   _  _____ ______ _      _      \s
                / _ \\ /  __ \\|  _  \\   ___ | \\ | ||  _  \\ ___ \\ |    | |     \s
               / /_\\ \\ |  | || | | |  ( _ )|  \\| || | | || |_/ / |    | |     \s
               |  _  | |  | || | | |  / _ \\| . ` || | | ||    /| |    | |     \s
               | | | | |__| || |/ /  |  __/| |\\  || |/ / | |\\ \\| |____| |____ \s
               \\_| |_/\\____/|_____/   \\___|\\_| \\_/|_____/\\_| \\_|\\____/\\____/ \s
                """);
        System.out.println("AI Signal Control Platform v0.1.0  started at http://localhost:8081");
        System.out.println("WebSocket endpoint:                 ws://localhost:8081/ws/live");
    }
}