package com.educationplatform.exception;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

public final class ApiPageRequest {
    private ApiPageRequest() {
    }

    public static PageRequest of(int page, int size, Sort sort) {
        // JPA's Query.setFirstResult accepts an int offset.
        if ((long) page * size > Integer.MAX_VALUE) {
            throw new ApiException(new ApiError(HttpStatus.BAD_REQUEST, "INVALID_PAGE_OFFSET",
                    "Произведение page и size не должно превышать 2147483647."));
        }
        return PageRequest.of(page, size, sort);
    }
}
