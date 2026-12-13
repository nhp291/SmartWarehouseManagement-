package com.iscms.backend.common.validation;

import com.iscms.backend.common.exception.BusinessException;

public final class MakerCheckerValidator {

    private MakerCheckerValidator() {
    }

    public static void assertDifferentActor(String creatorUsername, String approverUsername, String documentLabel) {
        if (creatorUsername != null && approverUsername != null
                && creatorUsername.equalsIgnoreCase(approverUsername)) {
            throw new BusinessException("Maker-checker violation: creator cannot approve or reject their own " + documentLabel);
        }
    }
}
