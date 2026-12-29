package com.example.delivflowbackend.invoice.dto;

import com.fasterxml.jackson.annotation.JsonSetter;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class UpdateInvoiceItemRequest {
    @Size(max = 200)
    private String name;
    @Size(max = 2000)
    private String description;
    @DecimalMin(value = "0.001", inclusive = true)
    @Digits(integer = 9, fraction = 3)
    @DecimalMax(value = "999999999.999", inclusive = true)
    private BigDecimal quantity;
    @DecimalMin(value = "0", inclusive = true)
    @Digits(integer = 13, fraction = 2)
    @DecimalMax(value = "9999999999999.99", inclusive = true)
    private BigDecimal unitPrice;
    private boolean nameSet;
    private boolean descriptionSet;
    private boolean quantitySet;
    private boolean unitPriceSet;

    public String getName() { return name; }
    @JsonSetter("name")
    public void setName(String name) { this.name = name; this.nameSet = true; }
    public String getDescription() { return description; }
    @JsonSetter("description")
    public void setDescription(String description) { this.description = description; this.descriptionSet = true; }
    public BigDecimal getQuantity() { return quantity; }
    @JsonSetter("quantity")
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; this.quantitySet = true; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    @JsonSetter("unitPrice")
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; this.unitPriceSet = true; }
    public boolean hasUpdates() { return nameSet || descriptionSet || quantitySet || unitPriceSet; }
    public boolean hasName() { return nameSet; }
    public boolean hasDescription() { return descriptionSet; }
    public boolean hasQuantity() { return quantitySet; }
    public boolean hasUnitPrice() { return unitPriceSet; }
}
