package com.example.eshop.catalog.controller;

import com.example.eshop.catalog.repository.*;
import com.example.eshop.catalog.service.impl.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@RestController
@RequestMapping("/internal/ai/catalog")
@RequiredArgsConstructor
@Transactional(readOnly=true)
public class AiCatalogBrowseController {
    private final ProductRepository products;
    private final ProductResponseService responses;
    private final CategoryRepository categories;
    private final BrandLogoRepository brands;

    @GetMapping("/products")
    public Object browse(@RequestParam(required=false) String query, @RequestParam(defaultValue="1") int page, @RequestParam(defaultValue="20") int size) {
        if (page < 1 || page > 100000 || size < 1 || size > 50 || query != null && (query.isBlank() || query.length() > 120)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid catalog page or query");
        Specification<com.example.eshop.catalog.model.Product> spec = query == null
                ? (root, q, cb) -> cb.and(cb.isTrue(root.get("isActive")), cb.or(cb.isFalse(root.get("deleted")),cb.isNull(root.get("deleted"))))
                : AiProductSearchService.matching(query);
        var found = products.findAll(spec, PageRequest.of(page-1, size, Sort.by("id")));
        var data = responses.toProductResponses(found.getContent());
        var names = responses.aiCategoryNames(data.stream().map(p -> p.getId()).toList());
        return Map.of("content", data.stream().map(p -> AiCatalogController.ProductCard.from(p,names.get(p.getId()))).toList(), "page", page, "size", size, "totalElements",found.getTotalElements(),"totalPages",found.getTotalPages());
    }

    @GetMapping("/metadata")
    public Object metadata() {
        var categoryRows = categories.findAllWithSubCategories().stream().filter(c -> Boolean.TRUE.equals(c.getStatus())).map(c -> {
            var row = new LinkedHashMap<String,Object>(); row.put("id",c.getId()); row.put("name",c.getName()); row.put("description",c.getDescription());
            row.put("subcategories",c.getSubCategories().stream().filter(s -> !Boolean.TRUE.equals(s.getDeleted()) && Boolean.TRUE.equals(s.getStatus())).map(s -> {
                var child = new LinkedHashMap<String,Object>(); child.put("id",s.getId()); child.put("name",s.getName()); child.put("description",s.getDescription()); return child;
            }).toList()); return row;
        }).toList();
        return Map.of("categories",categoryRows,"brands",brands.findAll(Sort.by("id")).stream().map(b -> Map.of("id",b.getId(),"name",b.getName())).toList());
    }
}
