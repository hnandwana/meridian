package io.superfans.meridian;

import org.springframework.boot.SpringApplication;

public class TestMeridianApplication {

    public static void main(String[] args) {
        SpringApplication.from(MeridianApplication::main).run(args);
    }

}