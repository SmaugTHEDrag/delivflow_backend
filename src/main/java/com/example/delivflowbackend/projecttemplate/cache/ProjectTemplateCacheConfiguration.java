package com.example.delivflowbackend.projecttemplate.cache;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ProjectTemplateCacheProperties.class)
public class ProjectTemplateCacheConfiguration {
}
