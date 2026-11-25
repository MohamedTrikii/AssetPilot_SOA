package com.assetpilot.asset_service.service;

import com.assetpilot.asset_service.domain.Equipment;

import java.util.Set;

public record EquipmentWritePrecondition(boolean wildcard, Set<Tag> strongTags) {

    public EquipmentWritePrecondition {
        strongTags = Set.copyOf(strongTags);
    }

    public boolean matches(Equipment equipment) {
        return wildcard || strongTags.contains(new Tag(equipment.getId(), equipment.getVersion()));
    }

    public record Tag(Long equipmentId, Long version) {
    }
}
