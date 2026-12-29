package com.example.delivflowbackend.projecttemplate.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.Size;

public class UpdateProjectTemplateRequest {
    @Size(max = 200)
    private String name;

    @Size(max = 20000)
    private String description;

    @Size(max = 200)
    private String defaultProjectName;

    @Size(max = 20000)
    private String defaultProjectDescription;

    private boolean nameSet;
    private boolean descriptionSet;
    private boolean defaultProjectNameSet;
    private boolean defaultProjectDescriptionSet;

    public String getName() {
        return name;
    }

    @JsonSetter("name")
    public void setName(String name) {
        this.name = name;
        this.nameSet = true;
    }

    public String getDescription() {
        return description;
    }

    @JsonSetter("description")
    public void setDescription(String description) {
        this.description = description;
        this.descriptionSet = true;
    }

    public String getDefaultProjectName() {
        return defaultProjectName;
    }

    @JsonSetter("defaultProjectName")
    public void setDefaultProjectName(String defaultProjectName) {
        this.defaultProjectName = defaultProjectName;
        this.defaultProjectNameSet = true;
    }

    public String getDefaultProjectDescription() {
        return defaultProjectDescription;
    }

    @JsonSetter("defaultProjectDescription")
    public void setDefaultProjectDescription(String defaultProjectDescription) {
        this.defaultProjectDescription = defaultProjectDescription;
        this.defaultProjectDescriptionSet = true;
    }

    public boolean hasName() {
        return nameSet;
    }

    public boolean hasDescription() {
        return descriptionSet;
    }

    public boolean hasDefaultProjectName() {
        return defaultProjectNameSet;
    }

    public boolean hasDefaultProjectDescription() {
        return defaultProjectDescriptionSet;
    }

    public boolean hasUpdates() {
        return nameSet || descriptionSet || defaultProjectNameSet || defaultProjectDescriptionSet;
    }

    public void validate() {
        if (nameSet && (name == null || name.isBlank())) {
            throw new IllegalArgumentException("Template name must not be blank");
        }
        if (defaultProjectNameSet && (defaultProjectName == null || defaultProjectName.isBlank())) {
            throw new IllegalArgumentException("Default project name must not be blank");
        }
    }
}
