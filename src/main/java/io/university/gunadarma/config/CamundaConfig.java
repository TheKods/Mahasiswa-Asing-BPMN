package io.university.gunadarma.config;

import io.camunda.client.annotation.Deployment;
import org.springframework.context.annotation.Configuration;

@Configuration
@Deployment(resources = {
    "classpath*:/bpmn/*.bpmn",
    "classpath*:/forms/*.form"
})
public class CamundaConfig {
}
