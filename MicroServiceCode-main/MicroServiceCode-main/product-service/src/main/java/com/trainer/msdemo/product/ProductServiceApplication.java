package com.trainer.msdemo.product;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Product catalog service. Trusts the identity/roles forwarded by the gateway
 * (X-Auth-User / X-Auth-Roles) and enforces AUTHORIZATION: reads are open to any
 * authenticated user, writes require ROLE_ADMIN.
 */
@SpringBootApplication
public class ProductServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ProductServiceApplication.class, args);
    }
}
