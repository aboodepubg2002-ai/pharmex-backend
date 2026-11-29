package com.example.test1.coverageAreaWarehouse;

import java.util.UUID;

import com.example.test1.coverageArea.CoverageArea;
import com.example.test1.warehouse.Warehouse;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "coverage_area_warehouse",
    uniqueConstraints = @UniqueConstraint(
        columnNames = {"warehouse_id", "coverage_area_id"}
    )
)
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter

public class CoverageAreaWarehouse {
    @Id
    @GeneratedValue(generator = "UUID")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY , optional = false)
    @JoinColumn(name = "warehouse_id" , nullable = false )
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY , optional = false)
    @JoinColumn(name = "coverage_area_id" , nullable = false )
    private CoverageArea coverageArea;


  
}
