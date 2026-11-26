package com.assetpilot.asset_service.web;

import com.assetpilot.asset_service.domain.Equipment;
import com.assetpilot.asset_service.exception.EquipmentPreconditionException;
import com.assetpilot.asset_service.service.EquipmentWritePrecondition;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class EquipmentEtag {

    private static final Pattern EQUIPMENT_TAG = Pattern.compile("equipment-(\\d+)-v(\\d+)");

    private EquipmentEtag() {
    }

    static String value(Equipment equipment) {
        return "\"equipment-" + equipment.getId() + "-v" + equipment.getVersion() + "\"";
    }

    static EquipmentWritePrecondition parseIfMatch(String header) {
        if (header == null) {
            throw EquipmentPreconditionException.required();
        }

        String value = header.trim();
        if ("*".equals(value)) {
            return new EquipmentWritePrecondition(true, Set.of());
        }
        if (value.isEmpty()) {
            throw EquipmentPreconditionException.invalid();
        }

        Set<EquipmentWritePrecondition.Tag> strongTags = new LinkedHashSet<>();
        int index = 0;
        int tagCount = 0;
        while (index < value.length()) {
            index = skipWhitespace(value, index);
            boolean weak = value.startsWith("W/", index);
            if (weak) {
                index += 2;
            }
            if (index >= value.length() || value.charAt(index) != '"') {
                throw EquipmentPreconditionException.invalid();
            }

            int opaqueStart = ++index;
            while (index < value.length() && value.charAt(index) != '"') {
                char character = value.charAt(index);
                if (!isEntityTagCharacter(character)) {
                    throw EquipmentPreconditionException.invalid();
                }
                index++;
            }
            if (index >= value.length()) {
                throw EquipmentPreconditionException.invalid();
            }

            String opaqueTag = value.substring(opaqueStart, index++);
            tagCount++;
            if (!weak) {
                addEquipmentTag(opaqueTag, strongTags);
            }

            index = skipWhitespace(value, index);
            if (index == value.length()) {
                break;
            }
            if (value.charAt(index++) != ',' || skipWhitespace(value, index) == value.length()) {
                throw EquipmentPreconditionException.invalid();
            }
        }

        if (tagCount == 0) {
            throw EquipmentPreconditionException.invalid();
        }
        return new EquipmentWritePrecondition(false, strongTags);
    }

    private static int skipWhitespace(String value, int index) {
        while (index < value.length() && (value.charAt(index) == ' ' || value.charAt(index) == '\t')) {
            index++;
        }
        return index;
    }

    private static boolean isEntityTagCharacter(char character) {
        return character == 0x21 || (character >= 0x23 && character <= 0x7e)
                || (character >= 0x80 && character <= 0xff);
    }

    private static void addEquipmentTag(String opaqueTag, Set<EquipmentWritePrecondition.Tag> strongTags) {
        Matcher matcher = EQUIPMENT_TAG.matcher(opaqueTag);
        if (!matcher.matches()) {
            return;
        }
        try {
            strongTags.add(new EquipmentWritePrecondition.Tag(
                    Long.parseLong(matcher.group(1)), Long.parseLong(matcher.group(2))));
        } catch (NumberFormatException ignored) {
            // A syntactically valid but unknown entity-tag cannot match this resource.
        }
    }
}
