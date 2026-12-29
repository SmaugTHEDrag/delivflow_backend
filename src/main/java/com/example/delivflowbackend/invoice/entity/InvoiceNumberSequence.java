package com.example.delivflowbackend.invoice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table(name = "invoice_number_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceNumberSequence {
    @EmbeddedId
    private InvoiceNumberSequenceId id;

    @Column(name = "last_number", nullable = false)
    @Builder.Default
    private long lastNumber = 0;
}
