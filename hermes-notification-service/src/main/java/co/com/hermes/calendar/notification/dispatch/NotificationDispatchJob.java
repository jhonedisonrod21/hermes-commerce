package co.com.hermes.calendar.notification.dispatch;

import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

/** Job de Quartz que dispara periódicamente el despacho de notificaciones vencidas. */
public class NotificationDispatchJob extends QuartzJobBean {

    // S6813: Quartz instancia el job por reflexión (constructor sin args) y Spring autowirea el campo
    // después vía SpringBeanJobFactory; la inyección por constructor no es aplicable a un QuartzJobBean.
    @Autowired
    @SuppressWarnings("java:S6813")
    private NotificationDispatcher dispatcher;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        dispatcher.dispatchDue();
    }
}
