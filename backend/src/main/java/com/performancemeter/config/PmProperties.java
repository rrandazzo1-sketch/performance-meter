package com.performancemeter.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "pm")
public record PmProperties(Ml ml, Demo demo, Cors cors, Security security) {

    public record Ml(String modelsDir) {
    }

    public record Demo(boolean seed) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Security(List<User> users) {
    }

    public record User(String username, String password, List<String> roles) {
    }
}
