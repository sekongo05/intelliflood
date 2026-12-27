package com.intelliflood.transformer;

import com.intelliflood.dto.UserOut;
import com.intelliflood.entity.User;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserTransformer {

    @Mapping(target = "role", expression = "java(u.getRole().name())")
    UserOut toOut(User u);
}
