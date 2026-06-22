package co.com.hermes.calendar.notification.render;

import org.springframework.stereotype.Component;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;

import java.util.Map;

/** Renderiza el cuerpo HTML de un email a partir de una plantilla Thymeleaf y su modelo. */
@Component
public class EmailRenderer {

    private final ITemplateEngine templateEngine;

    public EmailRenderer(ITemplateEngine templateEngine) {
        this.templateEngine = templateEngine;
    }

    public String render(String template, Map<String, Object> model) {
        Context context = new Context();
        context.setVariables(model);
        return templateEngine.process(template, context);
    }
}
