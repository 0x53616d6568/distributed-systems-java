package com.nullaccess.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.security.SecureRandom;
import java.util.Random;

@Configuration
public class GameBeans {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public Random gameRandom() {
        return new SecureRandom();
    }
}
