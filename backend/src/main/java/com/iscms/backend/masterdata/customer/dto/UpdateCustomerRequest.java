package com.iscms.backend.masterdata.customer.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateCustomerRequest(
        @NotBlank(message = "Customer name is required")
        @Size(max = 200)
        String name,

        @Size(max = 150)
        String contactName,

        @Size(max = 30)
        String phone,

        @Email(message = "Email must be valid")
        @Size(max = 150)
        String email,

        @Size(max = 500)
        String address
) {}
