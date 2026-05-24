package net.aigrama.travel.reimburse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TravelReimbursementApplication {

    public static void main(String[] args) {
        SpringApplication.run(TravelReimbursementApplication.class, args);
    }
}
