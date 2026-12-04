package com.example.eshop.ai.client;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

@FeignClient(name = "catalog-service")
public interface CatalogToolClient {
    @GetMapping("/internal/ai/catalog/products")
    JsonNode browse(@RequestHeader(value="Authorization",required=false) String bearer, @RequestParam(value="query",required=false) String query, @RequestParam("page") int page, @RequestParam("size") int size);
    @GetMapping("/internal/ai/catalog/metadata")
    JsonNode metadata(@RequestHeader(value="Authorization",required=false) String bearer);

    @GetMapping("/api/v1/admin/promotions")
    JsonNode promotions(@RequestHeader("Authorization") String bearer,@RequestParam(value="status",required=false) String status,@RequestParam("page") int page,@RequestParam("size") int size);
    @GetMapping("/api/v1/admin/promotions/{id}/skus")
    JsonNode promotionSkus(@RequestHeader("Authorization") String bearer,@PathVariable("id") long id,@RequestParam("page") int page,@RequestParam("size") int size);

    @PostMapping(value="/api/v1/product-scanner/recognize", consumes="multipart/form-data")
    JsonNode recognize(@RequestHeader("Authorization") String token,
        @org.springframework.web.bind.annotation.RequestPart("image") org.springframework.web.multipart.MultipartFile image);


    @PostMapping("/internal/ai/promotions/{id}/disable")
    JsonNode disablePromotion(@RequestHeader("Authorization") String token, @PathVariable("id") long id);

    @GetMapping("/internal/ai/products/{id}")
    JsonNode product(@RequestHeader(value = "Authorization", required = false) String token,
            @PathVariable("id") long id);

    @GetMapping("/internal/ai/skus/{id}")
    JsonNode sku(@RequestHeader(value = "Authorization", required = false) String token,
            @PathVariable("id") long id);

    @GetMapping("/internal/ai/products")
    JsonNode search(@RequestHeader(value = "Authorization", required = false) String token,
            @RequestParam("query") String query,
            @RequestParam(value = "minPrice", required = false) java.math.BigDecimal minPrice,
            @RequestParam(value = "maxPrice", required = false) java.math.BigDecimal maxPrice,
            @RequestParam(value = "inStock", required = false) Boolean inStock);

    @GetMapping("/internal/ai/inventory/{skuId}")
    JsonNode inventory(@RequestHeader("Authorization") String token, @PathVariable("skuId") long id);

    @GetMapping("/internal/ai/inventory/low-stock")
    JsonNode lowStock(@RequestHeader("Authorization") String token,
            @RequestParam("threshold") long threshold,
            @RequestParam("page") int page,
            @RequestParam("size") int size);

    @GetMapping("/internal/ai/promotions/{id}")
    JsonNode promotion(@RequestHeader("Authorization") String token, @PathVariable("id") long id);

    @PostMapping("/internal/ai/promotions")
    JsonNode createPromotion(@RequestHeader("Authorization") String token, @RequestBody JsonNode draft);
}
