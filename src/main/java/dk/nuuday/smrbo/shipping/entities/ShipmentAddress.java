package dk.nuuday.smrbo.shipping.entities;

import dk.nuuday.smrbo.model.stock.UpdateSerialItemRequest;
import dk.nuuday.smrbo.shipping.model.shipment.address.DeliveryNote;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "shipment_address")
@Builder
@Data
@AllArgsConstructor
@RequiredArgsConstructor
@EntityListeners(AuditingEntityListener.class)
public class ShipmentAddress implements Serializable {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "shipment_address_id_seq")
    @SequenceGenerator(name = "shipment_address_id_seq", sequenceName = "shipment_address_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "ao_id")
    private Integer aoId;

    @Size(max = 255)
    @Column(name = "name")
    private String name;

    @Column(name = "description", length = Integer.MAX_VALUE)
    private String description;

    @Size(max = 255)
    @Column(name = "address_1")
    private String address1;

    @Size(max = 255)
    @Column(name = "address_2")
    private String address2;

    @Size(max = 255)
    @Column(name = "city")
    private String city;

    @Size(max = 255)
    @Column(name = "postal")
    private String postal;

    @Size(max = 11)
    @Column(name = "phone", length = 11)
    private String phone;

    @Size(max = 255)
    @Column(name = "email")
    private String email;

    @Enumerated(EnumType.STRING)
    private DeliveryNote deliveryNote;

    @Enumerated(EnumType.STRING)
    private UpdateSerialItemRequest.EventEnum event;

    @NotNull
    @Column(name = "created_at", nullable = false)
    @CreatedDate
    private LocalDateTime createdAt;

    @NotNull
    @Column(name = "updated_at", nullable = false)
    @LastModifiedDate
    private LocalDateTime updatedAt;

    @Size(max = 255)
    @Column(name = "created_by")
    @CreatedBy
    private String createdBy;

    @Size(max = 255)
    @Column(name = "updated_by")
    @LastModifiedBy
    private String updatedBy;
}
