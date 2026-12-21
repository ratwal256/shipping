package dk.nuuday.smrbo.shipping.entities;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Entity
@Table(name = "distribution_order_value")
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Getter
@Setter
public class DistributionOrderValue implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "distribution_order_value_id_seq")
    @SequenceGenerator(name = "distribution_order_value_id_seq", sequenceName = "distribution_order_value_id_seq", allocationSize = 1)
    private Long id;

    @ManyToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "distribution_order_id")
    @JsonBackReference
    private DistributionOrder distributionOrder;
    private Integer storeId;
    private Integer quantity;
}
