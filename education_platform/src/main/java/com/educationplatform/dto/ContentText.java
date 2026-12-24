package com.educationplatform.dto;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = ContentText.Validator.class)
public @interface ContentText {

    int max();

    String message() default "Допустимо не более {max} символов.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ContentText, String> {

        private int max;

        @Override
        public void initialize(ContentText constraint) {
            max = constraint.max();
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            if (value == null) {
                return true;
            }
            if (value.indexOf(0) >= 0) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate("Строка не должна содержать символ NUL.")
                        .addConstraintViolation();
                return false;
            }
            if (value.codePoints().anyMatch(point -> point >= Character.MIN_SURROGATE
                    && point <= Character.MAX_SURROGATE)) {
                context.disableDefaultConstraintViolation();
                context.buildConstraintViolationWithTemplate("Строка должна содержать корректные символы Unicode.")
                        .addConstraintViolation();
                return false;
            }
            // Match PostgreSQL character limits when a symbol uses a Java surrogate pair.
            return value.codePointCount(0, value.length()) <= max;
        }
    }
}
