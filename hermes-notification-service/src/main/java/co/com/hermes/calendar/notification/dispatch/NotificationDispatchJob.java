package co.com.hermes.calendar.notification.dispatch;

import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.quartz.QuartzJobBean;

/** Job de Quartz que dispara periódicamente el despacho de notificaciones vencidas. */
public class NotificationDispatchJob extends QuartzJobBean {

    @Autowired
    private NotificationDispatcher dispatcher;

    @Override
    protected void executeInternal(JobExecutionContext context) {
        dispatcher.dispatchDue();
    }
}
