package com.campus360.util;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ZoneResolver {

    public record ZoneInfo(String id, String label) {}

    private static final Map<String, ZoneInfo> DISTRICT_TO_ZONE = new LinkedHashMap<>();

    static {
        register("ZONE_1", "Zone 1 — Chennai & nearby",
            List.of("Chennai", "Tiruvallur", "Chengalpattu", "Kancheepuram"));
        register("ZONE_2", "Zone 2 — West",
            List.of("Coimbatore", "Tiruppur", "Erode", "Nilgiris", "Salem", "Namakkal", "Karur", "Dharmapuri", "Krishnagiri"));
        register("ZONE_3", "Zone 3 — Central & North",
            List.of("Tiruchirappalli", "Thanjavur", "Tiruvarur", "Nagapattinam", "Mayiladuthurai", "Cuddalore",
                "Ariyalur", "Perambalur", "Pudukkottai", "Viluppuram", "Kallakurichi", "Tiruvannamalai",
                "Vellore", "Ranipet", "Tirupathur"));
        register("ZONE_4", "Zone 4 — South",
            List.of("Madurai", "Dindigul", "Theni", "Sivagangai", "Ramanathapuram", "Virudhunagar",
                "Tenkasi", "Tirunelveli", "Kanniyakumari", "Thoothukudi"));
    }

    private static void register(String id, String label, List<String> districts) {
        ZoneInfo info = new ZoneInfo(id, label);
        for (String d : districts) {
            DISTRICT_TO_ZONE.put(d.toLowerCase(Locale.ROOT), info);
        }
    }

    public static ZoneInfo resolve(String district) {
        if (district == null || district.isBlank()) return null;
        return DISTRICT_TO_ZONE.get(district.trim().toLowerCase(Locale.ROOT));
    }

    private ZoneResolver() {}
}
