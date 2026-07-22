package com.trainer.msdemo.product;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final Map<String, Product> catalog = new ConcurrentHashMap<>();

    public ProductController() {
        seed(new Product("p1", "Laptop", 1200.0));
        seed(new Product("p2", "Mechanical Keyboard", 90.0));
        seed(new Product("p3", "27-inch Monitor", 300.0));
    }
    private void seed(Product p) { catalog.put(p.id(), p); }

    // Any authenticated user (gateway already verified the JWT) can read.
    @GetMapping
    public Collection<Product> all() { return catalog.values(); }

    @GetMapping("/{id}")
    public Product one(@PathVariable String id) {
        Product p = catalog.get(id);
        if (p == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No product " + id);
        return p;
    }

    // Writes require ROLE_ADMIN -> AUTHORIZATION demo.
    @PostMapping
    public ResponseEntity<Product> create(@RequestBody Product p,
                                          @RequestHeader(value = "X-Auth-Roles", required = false) String roles) {
        requireAdmin(roles);
        String id = (p.id() == null || p.id().isBlank()) ? UUID.randomUUID().toString() : p.id();
        Product saved = new Product(id, p.name(), p.price());
        catalog.put(id, saved);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable String id,
                                       @RequestHeader(value = "X-Auth-Roles", required = false) String roles) {
        requireAdmin(roles);
        catalog.remove(id);
        return ResponseEntity.noContent().build();
    }

    private void requireAdmin(String roles) {
        if (roles == null || !roles.contains("ROLE_ADMIN")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Requires ROLE_ADMIN");
        }
    }
}
