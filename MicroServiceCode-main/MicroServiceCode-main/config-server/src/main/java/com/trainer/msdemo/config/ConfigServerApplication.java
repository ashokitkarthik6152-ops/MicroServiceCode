package com.trainer.msdemo.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * Centralized configuration server (native backend = reads YAML from a folder).
 * Services pull shared config from here at startup. Concept: CENTRALIZED CONFIG.
 * Services use optional import so they still boot if this server is down.
 */
@EnableConfigServer
@SpringBootApplication
public class ConfigServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
