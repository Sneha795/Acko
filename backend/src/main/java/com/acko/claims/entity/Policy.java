package com.acko.claims.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Policy {

    @Id
    @Column(name = "policy_no", length = 20)
    private String policyNo;

    @Column(name = "holder_first_name")
    private String holderFirstName;

    @Column(name = "city")
    private String city;

    @Column(name = "vehicle_make_model")
    private String vehicleMakeModel;

    @Column(name = "vehicle_reg_no")
    private String vehicleRegNo;

    @Column(name = "first_registration_date")
    private LocalDate firstRegistrationDate;

    @Column(name = "idv_inr")
    private Integer idvInr;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "zero_dep_addon")
    private Boolean zeroDepAddon;

    @Column(name = "ncb_percent")
    private Integer ncbPercent;

    @Column(name = "base_od_premium_inr")
    private Integer baseOdPremiumInr;
}
