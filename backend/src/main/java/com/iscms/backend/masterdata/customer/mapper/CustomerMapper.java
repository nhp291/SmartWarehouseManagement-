package com.iscms.backend.masterdata.customer.mapper;

import com.iscms.backend.masterdata.customer.dto.CustomerResponse;
import com.iscms.backend.masterdata.customer.entity.Customer;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface CustomerMapper {
    CustomerResponse toResponse(Customer customer);
}
