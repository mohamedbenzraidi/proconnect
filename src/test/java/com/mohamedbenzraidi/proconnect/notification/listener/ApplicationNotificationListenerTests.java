package com.mohamedbenzraidi.proconnect.notification.listener;

import com.mohamedbenzraidi.proconnect.notification.NotificationService;
import com.mohamedbenzraidi.proconnect.notification.NotificationType;
import com.mohamedbenzraidi.proconnect.opportunity.event.ApplicationStatusChangedEvent;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ApplicationNotificationListenerTests {

    @ParameterizedTest
    @CsvSource({"true,APPLICATION_ACCEPTED", "false,APPLICATION_REJECTED"})
    void statusChangeUsesMatchingNotificationType(boolean accepted, NotificationType expected) {
        NotificationService notificationService = mock(NotificationService.class);

        new ApplicationNotificationListener(notificationService).handleApplicationStatusChanged(
                new ApplicationStatusChangedEvent("a@example.com", UUID.randomUUID(), "Stage", UUID.randomUUID(), accepted));

        verify(notificationService).sendToUser(eq("a@example.com"), eq(expected), any(), any(), any());
    }
}
