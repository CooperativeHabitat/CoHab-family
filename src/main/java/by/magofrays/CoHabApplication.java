package by.magofrays;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CoHabApplication {

    static void main(String[] args) {
        SpringApplication.run(CoHabApplication.class, args);
    }

}
