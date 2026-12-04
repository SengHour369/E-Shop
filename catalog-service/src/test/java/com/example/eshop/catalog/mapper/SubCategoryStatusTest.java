package com.example.eshop.catalog.mapper;

import com.example.eshop.catalog.dto.request.SubCategoryRequest;
import com.example.eshop.catalog.model.SubCategory;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SubCategoryStatusTest {
    @Test void createsInactiveAndDefaultsMissingStatusToActive() {
        assertFalse(SubCategoryMapper.toEntity(SubCategoryRequest.builder().status(false).build()).getStatus());
        assertTrue(SubCategoryMapper.toEntity(new SubCategoryRequest()).getStatus());
    }
    @Test void updatesStatusAndPreservesItWhenOmitted() {
        SubCategory entity = SubCategory.builder().status(true).build();
        SubCategoryMapper.updateEntity(entity, SubCategoryRequest.builder().status(false).build());
        assertFalse(entity.getStatus());
        SubCategoryMapper.updateEntity(entity, new SubCategoryRequest());
        assertFalse(entity.getStatus());
        assertFalse(SubCategoryMapper.toSubCategoryResponse(entity).getStatus());
    }
}
