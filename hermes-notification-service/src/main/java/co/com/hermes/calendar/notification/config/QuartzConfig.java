package co.com.hermes.calendar.notification.config;

import co.com.hermes.calendar.notification.dispatch.NotificationDispatchJob;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Programa el latido de despacho con Quartz. Job-store en memoria por defecto (sin tablas QRTZ): la
 * seguridad multi-instancia la aporta el claim {@code SKIP LOCKED} de la cola. El modo clúster con
 * job-store JDBC es el endurecimiento si se prefiere coordinación nativa de Quartz.
 */
@Configuration
public class QuartzConfig {

    @Bean
    public JobDetail notificationDispatchJobDetail() {
        return JobBuilder.newJob(NotificationDispatchJob.class)
                .withIdentity("notificationDispatch")
                .storeDurably()
                .build();
    }

    @Bean
    public Trigger notificationDispatchTrigger(
            JobDetail notificationDispatchJobDetail,
            @Value("${hermes.notification.dispatch.interval-seconds:10}") int intervalSeconds) {
        return TriggerBuilder.newTrigger()
                .forJob(notificationDispatchJobDetail)
                .withIdentity("notificationDispatchTrigger")
                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInSeconds(intervalSeconds)
                        .repeatForever())
                .build();
    }
}
