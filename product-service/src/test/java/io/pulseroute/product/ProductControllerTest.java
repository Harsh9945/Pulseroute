package io.pulseroute.product;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ProductControllerTest {
    private ProductRepository products;
    private ProductController controller;

    @BeforeEach
    void setUp() {
        products = mock(ProductRepository.class);
        controller = new ProductController(products);
    }

    @Test
    void listsProductsWithRequestedPaginationAndSort() {
        Product product = product("SKU-1", "Keyboard");
        when(products.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(product), PageRequest.of(1, 5), 6));

        ProductController.PageResponse<Product> result = controller.list(1, 5, null, "name,desc");

        assertEquals(List.of(product), result.content());
        assertEquals(1, result.page());
        assertEquals(5, result.size());
        assertEquals(6, result.totalElements());
        verify(products).findAll(argThat((Pageable page) -> page.getPageNumber() == 1 && page.getPageSize() == 5
                && page.getSort().getOrderFor("name").getDirection() == Sort.Direction.DESC));
    }

    @Test
    void filtersProductsByCategoryIgnoringCase() {
        Product product = product("SKU-1", "Keyboard");
        when(products.findByCategoryIgnoreCase(eq("office"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(product)));

        ProductController.PageResponse<Product> result = controller.list(0, 20, "office", "id,asc");

        assertEquals(1, result.totalElements());
        verify(products).findByCategoryIgnoreCase(eq("office"), any(Pageable.class));
    }

    @Test
    void rejectsUnsupportedSortField() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.list(0, 20, null, "unknown,asc"));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(products);
    }

    @Test
    void createsProductWhenSkuIsAvailable() {
        ProductController.ProductRequest request = request("SKU-NEW", "Mouse");
        when(products.existsBySku("SKU-NEW")).thenReturn(false);
        when(products.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Product created = controller.create(request);

        assertEquals("SKU-NEW", created.getSku());
        assertEquals("Mouse", created.getName());
        assertEquals(new BigDecimal("19.99"), created.getPrice());
        verify(products).save(any(Product.class));
    }

    @Test
    void rejectsDuplicateSkuWithConflict() {
        when(products.existsBySku("SKU-1")).thenReturn(true);

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> controller.create(request("SKU-1", "Keyboard")));

        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(products, never()).save(any(Product.class));
    }

    @Test
    void returnsNotFoundForMissingProduct() {
        when(products.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.get(99L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    private Product product(String sku, String name) {
        return new Product(sku, name, "Test item", new BigDecimal("19.99"), "office");
    }

    private ProductController.ProductRequest request(String sku, String name) {
        return new ProductController.ProductRequest(sku, name, "Test item", new BigDecimal("19.99"), "office");
    }
}
