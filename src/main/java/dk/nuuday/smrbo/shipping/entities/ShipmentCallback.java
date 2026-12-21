package dk.nuuday.smrbo.shipping.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "shipment_callback")
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Setter
@Getter
@EntityListeners(AuditingEntityListener.class)
public class ShipmentCallback {
    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "shipment_callback_id_seq")
    @SequenceGenerator(name = "shipment_callback_id_seq", sequenceName = "shipment_callback_id_seq", allocationSize = 1)
    private Long id;
    private String callbackUrl;
    @Column(columnDefinition = "text")
    private String payload;
    @CreatedDate
    private LocalDateTime createdAt;
    @LastModifiedDate
    private LocalDateTime lastModifiedAt;
    private int retryCount;
}
