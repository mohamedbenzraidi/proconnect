package com.mohamedbenzraidi.proconnect.notification.listener;

import com.mohamedbenzraidi.proconnect.notification.NotificationService;
import com.mohamedbenzraidi.proconnect.notification.NotificationType;
import com.mohamedbenzraidi.proconnect.opportunity.ApplicationStatus;
import com.mohamedbenzraidi.proconnect.opportunity.event.ApplicationStatusChangedEvent;
import com.mohamedbenzraidi.proconnect.opportunity.event.ApplicationSubmittedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class ApplicationNotificationListener {

    private final NotificationService notificationService;

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleApplicationSubmitted(ApplicationSubmittedEvent event){
        notificationService.sendToUser(
                event.recruiterEmail(),
                NotificationType.NEW_APPLICATION,
                "New application",
                "You received a new job application.",
                Map.of(
                        "applicationId",
                        event.applicationId().toString()
                )
        );
    }

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleApplicationStatusChanged(ApplicationStatusChangedEvent event){

        ApplicationStatus status = event.accepted() ? ApplicationStatus.ACCEPTED : ApplicationStatus.REJECTED;
        String title = event.accepted() ? "Application accepted" : "Application rejected";
        String body = event.accepted()
                ? "Congratulations! Your application was accepted."
                : "Your application was not selected.";



        notificationService.sendToUser(
                event.applicantEmail(),
                NotificationType.NEW_APPLICATION,
                title,
                body,
                Map.of(
                        "applicationId",
                        event.applicationId().toString()
                )
        );
    }
}
