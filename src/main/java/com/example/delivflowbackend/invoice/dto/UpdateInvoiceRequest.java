package com.example.delivflowbackend.invoice.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public class UpdateInvoiceRequest {
    private UUID clientUserId;
    private LocalDate dueDate;
    @Size(max = 20000)
    private String description;
    private boolean clientUserIdSet;
    private boolean dueDateSet;
    private boolean descriptionSet;

    public UUID getClientUserId() { return clientUserId; }
    @JsonSetter("clientUserId")
    public void setClientUserId(UUID clientUserId) {
        this.clientUserId = clientUserId;
        this.clientUserIdSet = true;
    }
    public LocalDate getDueDate() { return dueDate; }
    @JsonSetter("dueDate")
    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
        this.dueDateSet = true;
    }
    public String getDescription() { return description; }
    @JsonSetter("description")
    public void setDescription(String description) {
        this.description = description;
        this.descriptionSet = true;
    }
    public boolean hasUpdates() {
        return clientUserIdSet || dueDateSet || descriptionSet;
    }
    public boolean hasClientUserId() { return clientUserIdSet; }
    public boolean hasDueDate() { return dueDateSet; }
    public boolean hasDescription() { return descriptionSet; }
}
