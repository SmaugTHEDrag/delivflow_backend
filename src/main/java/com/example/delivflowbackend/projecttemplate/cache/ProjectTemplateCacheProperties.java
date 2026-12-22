package com.example.delivflowbackend.projecttemplate.cache;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.cache.project-templates")
public class ProjectTemplateCacheProperties {
    private boolean enabled;
    private String environment = "local";
    private Duration listTtl = Duration.ofMinutes(5);
    private Duration detailTtl = Duration.ofMinutes(5);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public Duration getListTtl() {
        return listTtl;
    }

    public void setListTtl(Duration listTtl) {
        this.listTtl = listTtl;
    }

    public Duration getDetailTtl() {
        return detailTtl;
    }

    public void setDetailTtl(Duration detailTtl) {
        this.detailTtl = detailTtl;
    }
}
