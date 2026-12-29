package com.example.delivflowbackend.invoice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class InvoiceNumberSequenceId implements Serializable {
    @Column(name = "workspace_id")
    private UUID workspaceId;
    @Column(name = "year")
    private Integer year;
}
