# Product category and subcategory selection

The product form uses the original category/subcategory model. Sub-Category options come from actual subcategory records and are filtered by their category ID. Selecting another category clears a subcategory that does not belong to it. Before choosing a category, the subcategory selector is disabled. Categories without linked subcategories show an empty state.

Both category icons and subcategory images appear in the lookup and selected value when provided. Brand-logo records are maintained separately and are not presented as subcategory IDs.

The form stages subCategoryId through the existing approval flow. The server retains compatibility with independently staged categoryId/brandLogoId requests, but the current form does not emit that representation.
