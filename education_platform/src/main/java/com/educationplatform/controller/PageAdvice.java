package com.educationplatform.controller;

import com.educationplatform.security.AuthenticatedUser;
import com.educationplatform.exception.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.http.HttpStatus;

@ControllerAdvice(basePackages = {"com.educationplatform.controller.admin", "com.educationplatform.controller.student"})
public class PageAdvice {
    private final ApiExceptionHandler errors;

    public PageAdvice(ApiExceptionHandler errors) {
        this.errors = errors;
    }

    @ModelAttribute(value = "person", binding = false)
    AuthenticatedUser person(@AuthenticationPrincipal AuthenticatedUser principal) {
        return principal;
    }

    @ModelAttribute("path")
    String path(jakarta.servlet.http.HttpServletRequest req) {
        return req.getServletPath();
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ModelAndView conflict(DataIntegrityViolationException ex) {
        return failure(new ApiException(errors.handleIntegrityViolation(ex).getBody()));
    }

    @ExceptionHandler(ApiException.class)
    ModelAndView failure(ApiException ex) {
        var page = new ModelAndView("error");
        page.setStatus(HttpStatus.valueOf(ex.error().status()));
        return page.addObject("status", ex.error().status()).addObject("problem", ex.getMessage());
    }
}
