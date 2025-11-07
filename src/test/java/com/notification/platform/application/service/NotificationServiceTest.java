package com.notification.platform.application.service;

import com.notification.platform.application.dto.NotificationRequest;
import com.notification.platform.application.dto.NotificationResponse;
import com.notification.platform.domain.model.Channel;
import com.notification.platform.domain.model.Notification;
import com.notification.platform.domain.model.NotificationStatus;
import com.notification.platform.domain.service.NotificationRepository;
import com.notification.platform.infrastructure.observability.MetricsService;
import com.notification.platform.presentation.exception.InvalidChannelException;
import com.notification.platform.presentation.exception.NotificationNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {
    
    @Mock
    private NotificationRepository repository;
    
    @Mock
    private NotificationQueueService queueService;
    
    @Mock
    private MetricsService metricsService;
    
    private NotificationService notificationService;
    
    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(repository, queueService, metricsService);
    }
    
    @Test
    void testCreateNotification_ShouldSaveAndEnqueue() {
        // Given
        NotificationRequest request = new NotificationRequest();
        request.setUserId("user123");
        request.setCountry("USA");
        request.setChannel("EMAIL");
        request.setMessage("Test message");
        request.setScheduleAt(Instant.now());
        
        Notification savedNotification = Notification.create(
                request.getUserId(),
                request.getCountry(),
                Channel.EMAIL,
                request.getMessage(),
                request.getScheduleAt()
        );
        
        when(repository.save(any(Notification.class))).thenReturn(savedNotification);
        
        // When
        NotificationResponse response = notificationService.createNotification(request);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getUserId()).isEqualTo("user123");
        assertThat(response.getChannel()).isEqualTo("EMAIL");
        assertThat(response.getStatus()).isEqualTo(NotificationStatus.QUEUED.name());
        
        verify(repository, times(1)).save(any(Notification.class));
        verify(queueService, times(1)).enqueue(any(Notification.class));
        verify(metricsService, times(1)).recordNotificationCreated(eq("EMAIL"));
    }
    
    @Test
    void testGetStatus_ShouldReturnStatus() {
        // Given
        UUID notificationId = UUID.randomUUID();
        Notification notification = Notification.create(
                "user123", "USA", Channel.EMAIL, "Test", Instant.now()
        );
        notification.markAsSent();
        
        when(repository.findById(notificationId)).thenReturn(Optional.of(notification));
        
        // When
        var statusResponse = notificationService.getStatus(notificationId);
        
        // Then
        assertThat(statusResponse).isNotNull();
        assertThat(statusResponse.getStatus()).isEqualTo(NotificationStatus.SENT.name());
        verify(repository, times(1)).findById(notificationId);
    }
    
    @Test
    void testGetStatus_ShouldThrowNotificationNotFoundException_WhenNotFound() {
        // Given
        UUID notificationId = UUID.randomUUID();
        when(repository.findById(notificationId)).thenReturn(Optional.empty());
        
        // When & Then
        assertThatThrownBy(() -> notificationService.getStatus(notificationId))
                .isInstanceOf(NotificationNotFoundException.class)
                .hasMessageContaining("Notification not found: " + notificationId);
    }
    
    @Test
    void testCreateNotification_ShouldThrowInvalidChannelException_WhenChannelIsInvalid() {
        // Given
        NotificationRequest request = new NotificationRequest();
        request.setUserId("user123");
        request.setCountry("USA");
        request.setChannel("INVALID_CHANNEL");
        request.setMessage("Test message");
        request.setScheduleAt(Instant.now());
        
        // When & Then
        assertThatThrownBy(() -> notificationService.createNotification(request))
                .isInstanceOf(InvalidChannelException.class)
                .hasMessageContaining("Invalid channel 'INVALID_CHANNEL'")
                .hasMessageContaining("Valid channels are:");
    }
    
    @Test
    void testCreateNotification_ShouldHandleCaseInsensitiveChannel() {
        // Given
        NotificationRequest request = new NotificationRequest();
        request.setUserId("user123");
        request.setCountry("USA");
        request.setChannel("email"); // lowercase
        request.setMessage("Test message");
        request.setScheduleAt(Instant.now());
        
        Notification savedNotification = Notification.create(
                request.getUserId(),
                request.getCountry(),
                Channel.EMAIL,
                request.getMessage(),
                request.getScheduleAt()
        );
        
        when(repository.save(any(Notification.class))).thenReturn(savedNotification);
        
        // When
        NotificationResponse response = notificationService.createNotification(request);
        
        // Then
        assertThat(response).isNotNull();
        assertThat(response.getChannel()).isEqualTo("EMAIL");
        verify(repository, times(1)).save(any(Notification.class));
    }
}

