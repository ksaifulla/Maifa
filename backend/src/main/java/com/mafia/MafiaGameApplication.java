package com.mafia;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MafiaGameApplication {
    public static void main(String[] args) {
        SpringApplication.run(MafiaGameApplication.class, args);
    }
}
