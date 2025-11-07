package com.notification.platform.application.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Custom validation annotation for Channel enum validation.
 * 
 * Validates that a string value matches one of the valid Channel enum values.
 * Case-insensitive validation is supported.
 * 
 * Usage:
 * <pre>
 * {@code @ValidChannel(message = "Invalid channel value")}
 * private String channel;
 * </pre>
 */
@Documented
@Constraint(validatedBy = ChannelValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidChannel {
    
    String message() default "Invalid channel. Valid channels are: EMAIL, SMS, PUSH, SLACK";
    
    Class<?>[] groups() default {};
    
    Class<? extends Payload>[] payload() default {};
}

