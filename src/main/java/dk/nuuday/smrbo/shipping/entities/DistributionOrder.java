package dk.nuuday.smrbo.shipping.entities;

import com.fasterxml.jackson.annotation.JsonManagedReference;
import dk.nuuday.smrbo.shipping.model.distribution.DistributionOrderStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "distribution_order")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
@EntityListeners(AuditingEntityListener.class)
public class DistributionOrder implements Serializable {

    @Id
    @Column(name = "id", nullable = false)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "distribution_order_id_seq")
    @SequenceGenerator(name = "distribution_order_id_seq", sequenceName = "distribution_order_id_seq", allocationSize = 1)
    private Long id;
    private String itemNumber;
    private String itemDescription;
    private String itemGroupId;
    private Integer quantity;
    @ManyToOne
    @JoinColumn(name = "distribution_key_id")
    private DistributionKey distributionKey;
    @Enumerated(EnumType.STRING)
    private DistributionOrderStatus status;
    private LocalDate requestedDeliveryDate;
    private LocalDate orderDate;
    private boolean deductSellableStock;
    @CreatedDate
    private LocalDateTime createdAt;
    @CreatedBy
    private String createdBy;
    @LastModifiedDate
    private LocalDateTime updatedAt;
    @LastModifiedBy
    private String updatedBy;
    @OneToMany(fetch = FetchType.EAGER, mappedBy = "distributionOrder", cascade = CascadeType.ALL)
    @Builder.Default
    @JsonManagedReference
    private List<DistributionOrderValue> distributionOrderValues = new ArrayList<>();
}
