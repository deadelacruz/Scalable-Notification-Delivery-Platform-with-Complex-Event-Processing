package com.notification.platform.application.dto.validation;

import com.notification.platform.domain.model.Channel;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.util.Arrays;

/**
 * Validator implementation for @ValidChannel annotation.
 * 
 * Validates that the provided channel string matches one of the valid
 * Channel enum values. Validation is case-insensitive.
 */
public class ChannelValidator implements ConstraintValidator<ValidChannel, String> {
    
    @Override
    public void initialize(ValidChannel constraintAnnotation) {
        // No initialization needed
    }
    
    @Override
    public boolean isValid(String channel, ConstraintValidatorContext context) {
        // Allow null values - @NotNull should be used separately if null is not allowed
        if (channel == null || channel.isBlank()) {
            return true; // Let @NotNull handle null/blank validation
        }
        
        // Case-insensitive validation
        String upperChannel = channel.toUpperCase().trim();
        
        // Check if the channel matches any valid enum value
        boolean isValid = Arrays.stream(Channel.values())
                .anyMatch(validChannel -> validChannel.name().equals(upperChannel));
        
        // If invalid, customize the error message
        if (!isValid) {
            String validChannels = Arrays.stream(Channel.values())
                    .map(Channel::name)
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
            
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(
                    String.format("Invalid channel '%s'. Valid channels are: %s", channel, validChannels)
            ).addConstraintViolation();
        }
        
        return isValid;
    }
}

