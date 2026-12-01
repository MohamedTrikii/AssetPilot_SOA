package com.assetpilot.asset_service.repository;

import com.assetpilot.asset_service.domain.WarrantyAlert;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarrantyAlertRepository extends JpaRepository<WarrantyAlert, WarrantyAlert.Key> {
}
