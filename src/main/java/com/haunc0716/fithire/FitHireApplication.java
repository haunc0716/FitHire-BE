package com.haunc0716.fithire;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing
public class FitHireApplication {

    public static void main(String[] args) {
        SpringApplication.run(FitHireApplication.class, args);
    }

}
