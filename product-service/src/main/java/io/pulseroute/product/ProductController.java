package io.pulseroute.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.net.InetAddress;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductRepository products;
    public ProductController(ProductRepository products) { this.products = products; }

    @GetMapping
    public PageResponse<Product> list(@RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "20") int size,
                              @RequestParam(required = false) String category,
                              @RequestParam(defaultValue = "id,asc") String sort) {
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page or size");
        String[] sortParts = sort.split(",", 2);
        if (!sortParts[0].matches("id|sku|name|price|category|createdAt")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported sort field");
        if (sortParts.length == 2 && !sortParts[1].equalsIgnoreCase("asc") && !sortParts[1].equalsIgnoreCase("desc"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sort direction must be asc or desc");
        Sort.Direction direction = sortParts.length == 2 && sortParts[1].equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;
        PageRequest request = PageRequest.of(page, size, Sort.by(direction, sortParts[0]));
        Page<Product> result = (category == null || category.isBlank()) ? products.findAll(request) : products.findByCategoryIgnoreCase(category, request);
        return response(result);
    }
    @GetMapping("/search")
    public PageResponse<Product> search(@RequestParam("q") String query, @RequestParam(defaultValue = "0") int page,
                                @RequestParam(defaultValue = "20") int size) {
        if (page < 0 || size < 1 || size > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page or size");
        return response(products.findByNameContainingIgnoreCase(query, PageRequest.of(page, size, Sort.by("id"))));
    }
    @GetMapping("/{id}") public Product get(@PathVariable long id) { return find(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Product create(@Valid @RequestBody ProductRequest request) {
        if (products.existsBySku(request.sku())) throw new ResponseStatusException(HttpStatus.CONFLICT, "SKU already exists");
        return products.save(new Product(request.sku(), request.name(), request.description(), request.price(), request.category()));
    }
    @PutMapping("/{id}")
    public Product update(@PathVariable long id, @Valid @RequestBody ProductRequest request) {
        Product product = find(id); product.update(request.sku(), request.name(), request.description(), request.price(), request.category());
        return products.save(product);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) { products.delete(find(id)); }
    @GetMapping("/whoami")
    public Map<String, String> whoami() throws Exception {
        return Map.of("instanceId", System.getenv().getOrDefault("EUREKA_INSTANCE_ID", InetAddress.getLocalHost().getHostName()),
                "port", System.getProperty("server.port", "8080"));
    }
    private Product find(long id) { return products.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found")); }
    private <T> PageResponse<T> response(Page<T> page) { return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages()); }
    public record PageResponse<T>(java.util.List<T> content, int page, int size, long totalElements, int totalPages) {}
    public record ProductRequest(@NotBlank @Size(min=3,max=40) @Pattern(regexp="[A-Za-z0-9-]+") String sku, @NotBlank @Size(max=200) String name,
                                 @Size(max=2000) String description, @NotNull @DecimalMin("0.01") BigDecimal price,
                                 @Size(max=100) String category) {}
}
