package com.acko.claims.repository;

import com.acko.claims.entity.Garage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GarageRepository extends JpaRepository<Garage, String> {
}
