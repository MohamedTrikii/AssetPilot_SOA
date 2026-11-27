package com.assetpilot.notification.repository;

import com.assetpilot.notification.model.AssetHolderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetHolderRepository extends JpaRepository<AssetHolderEntity, String> {
}
