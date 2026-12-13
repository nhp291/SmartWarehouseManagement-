package com.iscms.backend.masterdata.category.mapper;

import com.iscms.backend.masterdata.category.dto.CategoryResponse;
import com.iscms.backend.masterdata.category.entity.Category;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CategoryMapper {
    CategoryResponse toResponse(Category category);
}
