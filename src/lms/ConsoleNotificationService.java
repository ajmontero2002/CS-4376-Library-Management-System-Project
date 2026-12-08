package lms;

public class ConsoleNotificationService implements NotificationService {
    @Override
    public void notifyHoldReady(String memberId, String titleId) {
        System.out.println("NOTIFICATION: Member " + memberId + ", title "
                + titleId + " is ready for pickup (3-day hold).");
    }
}
