package com.iscms.backend.masterdata.common;

public interface CustomerUsageChecker {
    boolean isCustomerReferenced(Long customerId);
}
